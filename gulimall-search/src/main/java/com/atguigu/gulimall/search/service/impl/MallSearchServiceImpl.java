package com.atguigu.gulimall.search.service.impl;

import com.alibaba.fastjson.JSON;
import com.atguigu.common.to.es.SkuEsModel;
import com.atguigu.gulimall.search.config.GulimallElasticSearchConfig;
import com.atguigu.gulimall.search.constant.EsConstant;
import com.atguigu.gulimall.search.service.MallSearchService;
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
import org.elasticsearch.search.sort.SortOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 商城检索服务实现
 */
@Slf4j
@Service
public class MallSearchServiceImpl implements MallSearchService {

    @Autowired
    private RestHighLevelClient client;

    @Override
    public SearchResult search(SearchParam param) {
        SearchResult result = null;

        // 1、根据检索参数动态构建 query DSL
        SearchRequest searchRequest = buildSearchRequest(param);
        try {
            // 2、执行检索
            SearchResponse response = client.search(searchRequest, GulimallElasticSearchConfig.COMMON_OPTIONS);
            // 3、分析响应数据，封装成页面需要的格式
            result = buildSearchResult(response, param);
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

        log.debug("构建的 DSL：{}", sourceBuilder);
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

        long total = 0;
        if (hits.getTotalHits() != null) {
            total = hits.getTotalHits().value;
        }
        result.setTotal(total);
        result.setPageNum(param.getPageNum());
        result.setTotalPages((int) (total / EsConstant.PRODUCT_PAGESIZE)
                + (total % EsConstant.PRODUCT_PAGESIZE == 0 ? 0 : 1));

        return result;
    }
}
