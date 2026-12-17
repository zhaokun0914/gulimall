package com.atguigu.gulimall.search.service.impl;

import com.alibaba.fastjson.JSON;
import com.atguigu.common.to.es.SkuEsModel;
import com.atguigu.common.utils.R;
import com.atguigu.gulimall.search.config.GulimallElasticSearchConfig;
import com.atguigu.gulimall.search.constant.EsConstant;
import com.atguigu.gulimall.search.feign.ProductFeignService;
import com.atguigu.gulimall.search.service.MallSearchService;
import com.atguigu.gulimall.search.vo.AttrResponseVo;
import com.atguigu.gulimall.search.vo.BrandVo;
import com.atguigu.gulimall.search.vo.SearchParam;
import com.atguigu.gulimall.search.vo.SearchResult;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.apache.lucene.search.join.ScoreMode;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.index.query.RangeQueryBuilder;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.SearchHits;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.search.fetch.subphase.highlight.HighlightBuilder;
import org.elasticsearch.search.fetch.subphase.highlight.HighlightField;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.bucket.nested.NestedAggregationBuilder;
import org.elasticsearch.search.aggregations.bucket.nested.ParsedNested;
import org.elasticsearch.search.aggregations.bucket.terms.ParsedLongTerms;
import org.elasticsearch.search.aggregations.bucket.terms.ParsedStringTerms;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.bucket.terms.TermsAggregationBuilder;
import org.elasticsearch.search.sort.SortOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 商城检索服务实现
 */
@Slf4j
@Service
public class MallSearchServiceImpl implements MallSearchService {

    @Autowired
    private RestHighLevelClient client;

    @Autowired
    private ProductFeignService productFeignService;

    @Override
    public SearchResult search(SearchParam param) {
        SearchResult result = null;

        // 1、根据检索参数动态构建 query DSL
        SearchRequest searchRequest = buildSearchRequest(param);
        try {
            // 2、执行检索
            SearchResponse response = client.search(searchRequest, GulimallElasticSearchConfig.COMMON_OPTIONS);
            // 打印 ES 返回的原始响应数据
            log.info("ES 检索原始响应：{}", response);
            // 3、分析响应数据，封装成页面需要的格式
            result = buildSearchResult(response, param);
            // 4、面包屑导航：根据已选筛选属性生成可取消的导航项
            buildNavs(param, result);
        } catch (IOException e) {
            log.error("检索商品失败", e);
        }
        return result;
    }

    /**
     * 构建检索请求：模糊匹配 + 过滤(属性、分类、品牌、价格区间、库存) + 排序 + 分页 + 高亮
     */
    private SearchRequest buildSearchRequest(SearchParam param) {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();

        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();

        // 1、全文匹配：按商品标题匹配关键字（参与评分）
        if (!StringUtils.isEmpty(param.getKeyword())) {
            boolQuery.must(QueryBuilders.matchQuery("skuTitle", param.getKeyword()));
        }

        // 2、过滤条件：分类
        if (param.getCatalog3Id() != null) {
            boolQuery.filter(QueryBuilders.termQuery("catalogId", param.getCatalog3Id()));
        }

        // 3、过滤条件：品牌，可多选
        if (param.getBrandId() != null && !param.getBrandId().isEmpty()) {
            boolQuery.filter(QueryBuilders.termsQuery("brandId", param.getBrandId()));
        }

        // 4、过滤条件：属性，attrs=1_5寸:8寸，属性为嵌套对象需用 nested 查询
        if (param.getAttrs() != null && !param.getAttrs().isEmpty()) {
            for (String attr : param.getAttrs()) {
                String[] s = attr.split("_");
                String attrId = s[0];
                String[] attrValues = s[1].split(":");
                BoolQueryBuilder nestedBoolQuery = QueryBuilders.boolQuery()
                        .must(QueryBuilders.termQuery("attrs.attrId", attrId))
                        .must(QueryBuilders.termsQuery("attrs.attrValue", attrValues));
                boolQuery.filter(QueryBuilders.nestedQuery("attrs", nestedBoolQuery, ScoreMode.None));
            }
        }

        // 5、过滤条件：是否有货，1 有货、0 无货
        if (param.getHasStock() != null) {
            boolQuery.filter(QueryBuilders.termQuery("hasStock", param.getHasStock() == 1));
        }

        // 6、过滤条件：价格区间，形式为 1_500 / _500 / 500_
        if (!StringUtils.isEmpty(param.getSkuPrice())) {
            RangeQueryBuilder rangeQuery = QueryBuilders.rangeQuery("skuPrice");
            String skuPrice = param.getSkuPrice();
            if (skuPrice.startsWith("_")) {
                // _500：不限下限
                rangeQuery.lte(skuPrice.substring(1));
            } else if (skuPrice.endsWith("_")) {
                // 500_：不限上限
                rangeQuery.gte(skuPrice.substring(0, skuPrice.length() - 1));
            } else {
                // 1_500：区间
                String[] price = skuPrice.split("_");
                rangeQuery.gte(price[0]).lte(price[1]);
            }
            boolQuery.filter(rangeQuery);
        }

        sourceBuilder.query(boolQuery);

        // 7、排序：sort=hotScore_asc/desc
        if (!StringUtils.isEmpty(param.getSort())) {
            String[] sort = param.getSort().split("_");
            SortOrder order = "asc".equalsIgnoreCase(sort[1]) ? SortOrder.ASC : SortOrder.DESC;
            sourceBuilder.sort(sort[0], order);
        }

        // 8、分页：from = (pageNum - 1) * size
        sourceBuilder.from((param.getPageNum() - 1) * EsConstant.PRODUCT_PAGESIZE);
        sourceBuilder.size(EsConstant.PRODUCT_PAGESIZE);

        // 9、高亮：把匹配到的标题用标签包起来
        if (!StringUtils.isEmpty(param.getKeyword())) {
            HighlightBuilder highlightBuilder = new HighlightBuilder();
            highlightBuilder.field("skuTitle");
            highlightBuilder.preTags("<b style='color:red'>");
            highlightBuilder.postTags("</b>");
            sourceBuilder.highlighter(highlightBuilder);
        }

        // 10、聚合分析：品牌、分类、属性，供页面筛选条件展示
        TermsAggregationBuilder brandAgg = AggregationBuilders.terms("brand_agg").field("brandId").size(50);
        brandAgg.subAggregation(AggregationBuilders.terms("brand_name_agg").field("brandName").size(1));
        brandAgg.subAggregation(AggregationBuilders.terms("brand_img_agg").field("brandImg").size(1));
        sourceBuilder.aggregation(brandAgg);

        TermsAggregationBuilder catalogAgg = AggregationBuilders.terms("catalog_agg").field("catalogId").size(20);
        catalogAgg.subAggregation(AggregationBuilders.terms("catalog_name_agg").field("catalogName").size(1));
        sourceBuilder.aggregation(catalogAgg);

        NestedAggregationBuilder attrAgg = AggregationBuilders.nested("attr_agg", "attrs");
        TermsAggregationBuilder attrIdAgg = AggregationBuilders.terms("attr_id_agg").field("attrs.attrId");
        attrIdAgg.subAggregation(AggregationBuilders.terms("attr_name_agg").field("attrs.attrName").size(1));
        attrIdAgg.subAggregation(AggregationBuilders.terms("attr_value_agg").field("attrs.attrValue").size(50));
        attrAgg.subAggregation(attrIdAgg);
        sourceBuilder.aggregation(attrAgg);

        log.info("构建的 DSL：{}", sourceBuilder);
        return new SearchRequest(new String[]{EsConstant.PRODUCT_INDEX}, sourceBuilder);
    }

    /**
     * 解析检索结果：商品列表、分页信息以及标题高亮
     */
    private SearchResult buildSearchResult(SearchResponse response, SearchParam param) {
        SearchResult result = new SearchResult();

        SearchHits hits = response.getHits();
        List<SkuEsModel> products = new ArrayList<>();
        for (SearchHit hit : hits.getHits()) {
            SkuEsModel skuEsModel = JSON.parseObject(hit.getSourceAsString(), SkuEsModel.class);

            // 用高亮后的标题替换原标题
            if (!StringUtils.isEmpty(param.getKeyword())) {
                HighlightField highlightField = hit.getHighlightFields().get("skuTitle");
                if (highlightField != null && highlightField.fragments().length > 0) {
                    skuEsModel.setSkuTitle(highlightField.fragments()[0].string());
                }
            }
            products.add(skuEsModel);
        }
        result.setProduct(products);

        // 聚合信息：当前结果涉及到的品牌
        List<SearchResult.BrandVo> brands = new ArrayList<>();
        ParsedLongTerms brandAgg = response.getAggregations().get("brand_agg");
        for (Terms.Bucket bucket : brandAgg.getBuckets()) {
            SearchResult.BrandVo brandVo = new SearchResult.BrandVo();
            brandVo.setBrandId(bucket.getKeyAsNumber().longValue());
            ParsedStringTerms nameAgg = bucket.getAggregations().get("brand_name_agg");
            if (!nameAgg.getBuckets().isEmpty()) {
                brandVo.setBrandName(nameAgg.getBuckets().get(0).getKeyAsString());
            }
            ParsedStringTerms imgAgg = bucket.getAggregations().get("brand_img_agg");
            if (!imgAgg.getBuckets().isEmpty()) {
                brandVo.setBrandImg(imgAgg.getBuckets().get(0).getKeyAsString());
            }
            brands.add(brandVo);
        }
        result.setBrands(brands);

        // 聚合信息：当前结果涉及到的分类
        List<SearchResult.CatalogVo> catalogs = new ArrayList<>();
        ParsedLongTerms catalogAgg = response.getAggregations().get("catalog_agg");
        for (Terms.Bucket bucket : catalogAgg.getBuckets()) {
            SearchResult.CatalogVo catalogVo = new SearchResult.CatalogVo();
            catalogVo.setCatalogId(bucket.getKeyAsNumber().longValue());
            ParsedStringTerms nameAgg = bucket.getAggregations().get("catalog_name_agg");
            if (!nameAgg.getBuckets().isEmpty()) {
                catalogVo.setCatalogName(nameAgg.getBuckets().get(0).getKeyAsString());
            }
            catalogs.add(catalogVo);
        }
        result.setCatalogs(catalogs);

        // 聚合信息：当前结果涉及到的属性（attrs 为嵌套类型，需从 nested 聚合中取）
        List<SearchResult.AttrVo> attrs = new ArrayList<>();
        ParsedNested attrAgg = response.getAggregations().get("attr_agg");
        ParsedLongTerms attrIdAgg = attrAgg.getAggregations().get("attr_id_agg");
        for (Terms.Bucket bucket : attrIdAgg.getBuckets()) {
            SearchResult.AttrVo attrVo = new SearchResult.AttrVo();
            attrVo.setAttrId(bucket.getKeyAsNumber().longValue());
            ParsedStringTerms nameAgg = bucket.getAggregations().get("attr_name_agg");
            if (!nameAgg.getBuckets().isEmpty()) {
                attrVo.setAttrName(nameAgg.getBuckets().get(0).getKeyAsString());
            }
            ParsedStringTerms valueAgg = bucket.getAggregations().get("attr_value_agg");
            attrVo.setAttrValue(valueAgg.getBuckets().stream()
                    .map(Terms.Bucket::getKeyAsString)
                    .collect(Collectors.toList()));
            attrs.add(attrVo);
        }
        result.setAttrs(attrs);

        long total = 0;
        if (hits.getTotalHits() != null) {
            total = hits.getTotalHits().value;
        }
        result.setTotal(total);
        result.setPageNum(param.getPageNum());
        result.setTotalPages((int) (total / EsConstant.PRODUCT_PAGESIZE)
                + (total % EsConstant.PRODUCT_PAGESIZE == 0 ? 0 : 1));

        // 分页导航：把 1..总页数 的页码封装成可遍历集合，供页面渲染分页条
        List<Integer> pageNavs = new ArrayList<>();
        for (int i = 1; i <= result.getTotalPages(); i++) {
            pageNavs.add(i);
        }
        result.setPageNavs(pageNavs);

        return result;
    }

    /**
     * P190 面包屑导航：根据选中的筛选属性（attrs=attrId_attrValue）生成导航项。
     * 属性名通过 Feign 远程调用商品服务查询，失败时退化为 attrId。
     */
    private void buildNavs(SearchParam param, SearchResult result) {
        List<SearchResult.NavVo> navs = new ArrayList<>();
        String queryString = param.get_queryString();

        // 1、属性筛选：生成面包屑，并记录已选属性 id 供页面隐藏对应筛选区
        List<String> attrs = param.getAttrs();
        if (attrs != null && !attrs.isEmpty()) {
            for (String attr : attrs) {
                String[] s = attr.split("_", 2);
                if (s.length != 2) {
                    continue;
                }
                String attrId = s[0];
                String attrValue = s[1];

                SearchResult.NavVo navVo = new SearchResult.NavVo();
                navVo.setNavValue(attrValue);
                navVo.setNavName(queryAttrName(attrId));
                navVo.setLink(replaceQueryString(queryString, "attrs", attr));
                navs.add(navVo);

                result.getAttrIds().add(Long.parseLong(attrId));
            }
        }

        // 2、品牌筛选：远程查品牌名，多个品牌名拼接展示；取消链接移除所有 brandId
        if (param.getBrandId() != null && !param.getBrandId().isEmpty()) {
            SearchResult.NavVo navVo = new SearchResult.NavVo();
            navVo.setNavName("品牌");
            navVo.setNavValue(queryBrandNames(param.getBrandId()));
            String link = queryString;
            if (!StringUtils.isEmpty(link)) {
                for (Long brandId : param.getBrandId()) {
                    link = removeQueryParam(link, "brandId", String.valueOf(brandId));
                }
            }
            navVo.setLink(StringUtils.isEmpty(link) ? "/list.html" : "/list.html?" + link);
            navs.add(navVo);
        }

        result.setNavs(navs);
    }

    /**
     * 远程查询品牌名，多个用“、”拼接；失败则用 brandId 兜底。
     */
    private String queryBrandNames(List<Long> brandIds) {
        try {
            R r = productFeignService.brandsInfo(brandIds);
            if (r != null && r.getCode() == 0 && r.get("brand") != null) {
                List<BrandVo> brands = JSON.parseArray(
                        JSON.toJSONString(r.get("brand")), BrandVo.class);
                if (brands != null && !brands.isEmpty()) {
                    return brands.stream().map(BrandVo::getName)
                            .collect(Collectors.joining("、"));
                }
            }
        } catch (Exception e) {
            log.warn("远程查询品牌名失败，brandIds={}", brandIds, e);
        }
        return brandIds.stream().map(String::valueOf).collect(Collectors.joining("、"));
    }

    /**
     * 远程查询属性名，失败则用 attrId 兜底，保证商品服务不可用时检索页仍可展示。
     */
    private String queryAttrName(String attrId) {
        try {
            R r = productFeignService.attrInfo(Long.parseLong(attrId));
            if (r != null && r.getCode() == 0 && r.get("attr") != null) {
                AttrResponseVo attrVo = JSON.parseObject(
                        JSON.toJSONString(r.get("attr")), AttrResponseVo.class);
                if (attrVo != null && !StringUtils.isEmpty(attrVo.getAttrName())) {
                    return attrVo.getAttrName();
                }
            }
        } catch (Exception e) {
            log.warn("远程查询属性名失败，attrId={}", attrId, e);
        }
        return attrId;
    }

    /**
     * P191 取消筛选后的跳转地址：从查询串中移除指定参数（key=value）。
     * 浏览器对中文/空格编码（空格为 %20），而 URLEncoder 把空格编为 +，需统一处理；
     * 同时兼容未编码的查询串（如 MockMvc 直接传参）。
     */
    private String replaceQueryString(String queryString, String key, String value) {
        if (StringUtils.isEmpty(queryString)) {
            return "/list.html";
        }
        String encoded;
        try {
            encoded = URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            encoded = value;
        }
        String replaced = removeQueryParam(queryString, key, encoded);
        replaced = removeQueryParam(replaced, key, value);
        return "/list.html?" + replaced;
    }

    /**
     * 从查询串中移除 key=value，并清理多余的 & 分隔符。
     */
    private String removeQueryParam(String queryString, String key, String value) {
        if (StringUtils.isEmpty(queryString)) {
            return "";
        }
        return queryString.replace(key + "=" + value, "")
                .replace("&&", "&").replaceAll("^&", "").replaceAll("&$", "");
    }
}
