package com.atguigu.gulimall.search;

import com.alibaba.fastjson.JSON;
import com.atguigu.common.to.es.SkuEsModel;
import com.atguigu.gulimall.search.config.GulimallElasticSearchConfig;
import com.atguigu.gulimall.search.constant.EsConstant;
import com.atguigu.gulimall.search.service.MallSearchService;
import com.atguigu.gulimall.search.vo.SearchParam;
import com.atguigu.gulimall.search.vo.SearchResult;
import lombok.Data;
import org.apache.commons.lang.StringEscapeUtils;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.action.index.IndexResponse;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.common.xcontent.XContentType;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.bucket.terms.TermsAggregationBuilder;
import org.elasticsearch.search.aggregations.metrics.Avg;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.search.sort.SortOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * high-level-client API 测试。
 *
 * Query DSL 整理版中的每个示例都对应一个测试方法，便于对照学习。
 */
@RunWith(SpringRunner.class)
@SpringBootTest
public class GulimallSearchApplicationTests {

    @Autowired
    private RestHighLevelClient client;

    @Autowired
    private MallSearchService mallSearchService;

    @Autowired
    private WebApplicationContext webApplicationContext;

    /**
     * 验证 RestHighLevelClient 已成功注入 Spring 容器。
     */
    @Test
    public void contextLoads() {
        System.out.println(client);
    }

    /**
     * 保存数据到 ES（索引不存在时自动创建，已存在相同 id 则更新）。
     */
    @Test
    public void indexData() throws IOException {
        IndexRequest indexRequest = new IndexRequest("users");
        indexRequest.id("1");

        User user = new User();
        user.setUserName("zhangsan");
        user.setAge(18);
        user.setGender("男");
        String jsonString = JSON.toJSONString(user);
        indexRequest.source(jsonString, XContentType.JSON);

        IndexResponse index = client.index(indexRequest, GulimallElasticSearchConfig.COMMON_OPTIONS);
        System.out.println(index);
    }

    /**
     * 检索 bank 索引中 address 包含 mill 的记录。
     */
    @Test
    public void searchData() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchQuery("address", "mill"));
        execute("P125 基础检索", sourceBuilder);
    }

    // ------------------------------------------------------------------
    // 一、Query DSL 基础查询
    // ------------------------------------------------------------------

    /**
     * GET bank/_search { "query": {"match_all": {}}, "from":0, "size":5,
     *                    "sort":[{"account_number":{"order":"desc"}}] }
     */
    @Test
    public void matchAllWithSortAndPage() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchAllQuery());
        sourceBuilder.from(0);
        sourceBuilder.size(5);
        sourceBuilder.sort("account_number", SortOrder.DESC);
        execute("match_all + 分页 + 排序", sourceBuilder);
    }

    /**
     * GET bank/_search { "query": {"match_all": {}}, "from":0, "size":5,
     *                    "_source": ["age","balance"] }
     */
    @Test
    public void sourceFilter() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchAllQuery());
        sourceBuilder.from(0);
        sourceBuilder.size(5);
        sourceBuilder.fetchSource(new String[]{"age", "balance"}, null);
        execute("_source 只返回 age 和 balance", sourceBuilder);
    }

    /**
     * GET bank/_search { "query": {"match": {"account_number": "20"}} }
     * 非字符串字段：精确匹配。
     */
    @Test
    public void matchNumber() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchQuery("account_number", "20"));
        execute("match 非字符串精确匹配 account_number=20", sourceBuilder);
    }

    /**
     * GET bank/_search { "query": {"match": {"address": "mill"}} }
     * 字符串字段：全文检索，带相关性得分。
     */
    @Test
    public void matchString() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchQuery("address", "mill"));
        execute("match 字符串全文检索 address=mill", sourceBuilder);
    }

    /**
     * GET bank/_search { "query": {"match": {"address": "mill road"}} }
     * 多个单词：分词后全文检索（match 或 road 或 mill road）。
     */
    @Test
    public void matchMultipleWords() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchQuery("address", "mill road"));
        execute("match 多词分词检索 address=mill road", sourceBuilder);
    }

    /**
     * GET bank/_search { "query": {"match_phrase": {"address": "mill road"}} }
     * 短语匹配：不分词，作为一个整体匹配。
     */
    @Test
    public void matchPhrase() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchPhraseQuery("address", "mill road"));
        execute("match_phrase 短语匹配 address=mill road", sourceBuilder);
    }

    /**
     * GET bank/_search { "query": {"multi_match": {"query":"mill",
     *                    "fields":["state","address"]}} }
     */
    @Test
    public void multiMatch() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.multiMatchQuery("mill", "state", "address"));
        execute("multi_match 多字段匹配 mill", sourceBuilder);
    }

    // ------------------------------------------------------------------
    // 二、bool 复合查询
    // ------------------------------------------------------------------

    /**
     * bool must：address 含 mill 且 gender 为 M。
     */
    @Test
    public void boolMust() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.boolQuery()
                .must(QueryBuilders.matchQuery("address", "mill"))
                .must(QueryBuilders.matchQuery("gender", "M")));
        execute("bool must 两个条件同时满足", sourceBuilder);
    }

    /**
     * bool must + should：在满足 must 的基础上，address 含 lane 的得分更高。
     */
    @Test
    public void boolMustShould() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.boolQuery()
                .must(QueryBuilders.matchQuery("address", "mill"))
                .must(QueryBuilders.matchQuery("gender", "M"))
                .should(QueryBuilders.matchQuery("address", "lane")));
        execute("bool must + should 提高相关性得分", sourceBuilder);
    }

    /**
     * bool must + should + must_not：email 不能包含 baluba.com。
     */
    @Test
    public void boolMustShouldMustNot() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.boolQuery()
                .must(QueryBuilders.matchQuery("address", "mill"))
                .must(QueryBuilders.matchQuery("gender", "M"))
                .should(QueryBuilders.matchQuery("address", "lane"))
                .mustNot(QueryBuilders.matchQuery("email", "baluba.com")));
        execute("bool must + should + must_not", sourceBuilder);
    }

    /**
     * bool must + filter：过滤 balance 在 10000~20000 之间，不参与算分。
     */
    @Test
    public void boolFilterRange() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.boolQuery()
                .must(QueryBuilders.matchQuery("address", "mill"))
                .filter(QueryBuilders.rangeQuery("balance").gte(10000).lte(20000)));
        execute("bool must + filter range 区间过滤", sourceBuilder);
    }

    /**
     * term：非 text 字段精确匹配 age=28，配合 match 查询 address。
     */
    @Test
    public void termAndMatch() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.boolQuery()
                .must(QueryBuilders.termQuery("age", "28"))
                .must(QueryBuilders.matchQuery("address", "990 Mill Road")));
        execute("term 精确匹配 age=28 + match address", sourceBuilder);
    }

    // ------------------------------------------------------------------
    // 三、aggregations 聚合
    // ------------------------------------------------------------------

    /**
     * 搜索 address 含 mill 的人的年龄分布和平均年龄，不显示详情（size=0）。
     */
    @Test
    public void aggregations() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchQuery("address", "mill"));
        sourceBuilder.aggregation(AggregationBuilders.terms("group_by_state").field("age"));
        sourceBuilder.aggregation(AggregationBuilders.avg("avg_age").field("age"));
        sourceBuilder.size(0);

        SearchResponse response = execute("聚合：年龄分布 + 平均年龄（size=0）", sourceBuilder);

        Terms ageTerms = response.getAggregations().get("group_by_state");
        for (Terms.Bucket bucket : ageTerms.getBuckets()) {
            System.out.println("年龄 " + bucket.getKeyAsString() + " -> " + bucket.getDocCount() + " 人");
        }
        Avg avgAge = response.getAggregations().get("avg_age");
        System.out.println("平均年龄：" + avgAge.getValue());
    }

    /**
     * 复杂聚合 1：按年龄聚合，并求每个年龄段的平均薪资。
     */
    @Test
    public void nestedAggregationAvgSalary() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchAllQuery());
        TermsAggregationBuilder ageAgg = AggregationBuilders.terms("age_avg")
                .field("age")
                .size(1000)
                .subAggregation(AggregationBuilders.avg("banlances_avg").field("balance"));
        sourceBuilder.aggregation(ageAgg);

        SearchResponse response = execute("嵌套聚合：每个年龄段的平均薪资", sourceBuilder);

        Terms ages = response.getAggregations().get("age_avg");
        for (Terms.Bucket ageBucket : ages.getBuckets()) {
            Avg avg = ageBucket.getAggregations().get("banlances_avg");
            System.out.println("年龄 " + ageBucket.getKeyAsString() + " 平均薪资：" + avg.getValue());
        }
    }

    /**
     * 复杂聚合 2：查出所有年龄分布，以及各年龄段中 M/F 的平均薪资和总体平均薪资。
     */
    @Test
    public void nestedAggregationByGender() throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
        sourceBuilder.query(QueryBuilders.matchAllQuery());
        sourceBuilder.size(1000);

        TermsAggregationBuilder genderAgg = AggregationBuilders.terms("gender_agg")
                .field("gender.keyword")
                .size(100)
                .subAggregation(AggregationBuilders.avg("balance_avg").field("balance"));
        TermsAggregationBuilder ageAgg = AggregationBuilders.terms("age_agg")
                .field("age")
                .size(100)
                .subAggregation(genderAgg)
                .subAggregation(AggregationBuilders.avg("balance_avg").field("balance"));
        sourceBuilder.aggregation(ageAgg);

        SearchResponse response = execute("嵌套聚合：各年龄段按性别统计平均薪资", sourceBuilder);

        Terms ages = response.getAggregations().get("age_agg");
        for (Terms.Bucket ageBucket : ages.getBuckets()) {
            Avg overallAvg = ageBucket.getAggregations().get("balance_avg");
            System.out.println("年龄 " + ageBucket.getKeyAsString() + " 总体平均薪资：" + overallAvg.getValue());
            Terms genders = ageBucket.getAggregations().get("gender_agg");
            for (Terms.Bucket genderBucket : genders.getBuckets()) {
                Avg genderAvg = genderBucket.getAggregations().get("balance_avg");
                System.out.println("  " + genderBucket.getKeyAsString() + " 平均薪资：" + genderAvg.getValue());
            }
        }
    }

    // ------------------------------------------------------------------
    // 四、P179 检索服务：SearchRequest 构建与检索
    // ------------------------------------------------------------------

    /**
     * 验证检索服务能根据页面参数构建 DSL、执行检索并封装结果。
     * 需先向 product 索引导入商品数据。
     */
    @Test
    public void productSearch() {
        SearchParam param = new SearchParam();
        param.setKeyword("华为");

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== 检索服务：keyword=华为 =====");
        if (result == null) {
            System.out.println("检索失败，未返回结果");
            return;
        }
        System.out.println("命中总数：" + result.getTotal() + "，总页数：" + result.getTotalPages());

        System.out.println("--- 商品列表 ---");
        for (SkuEsModel product : result.getProduct()) {
            System.out.println("  skuId=" + product.getSkuId()
                    + ", spuId=" + product.getSpuId()
                    + ", title=" + product.getSkuTitle()
                    + ", price=" + product.getSkuPrice()
                    + ", brandId=" + product.getBrandId()
                    + ", catalogId=" + product.getCatalogId()
                    + ", hasStock=" + product.isHasStock()
                    + ", saleCount=" + product.getSaleCount()
                    + ", hotScore=" + product.getHotScore());
        }

        System.out.println("--- 品牌聚合 ---");
        for (SearchResult.BrandVo brand : result.getBrands()) {
            System.out.println("  brandId=" + brand.getBrandId()
                    + ", brandName=" + brand.getBrandName()
                    + ", brandImg=" + brand.getBrandImg());
        }
        System.out.println("--- 分类聚合 ---");
        for (SearchResult.CatalogVo catalog : result.getCatalogs()) {
            System.out.println("  catalogId=" + catalog.getCatalogId()
                    + ", catalogName=" + catalog.getCatalogName());
        }
        System.out.println("--- 属性聚合 ---");
        for (SearchResult.AttrVo attr : result.getAttrs()) {
            System.out.println("  attrId=" + attr.getAttrId()
                    + ", attrName=" + attr.getAttrName()
                    + ", attrValue=" + attr.getAttrValue());
        }
    }

    // ------------------------------------------------------------------
    // 五、P180 排序、分页、高亮测试
    // ------------------------------------------------------------------

    /**
     * 排序：sort=skuPrice_desc，验证结果按价格降序排列。
     */
    @Test
    public void productSearchSort() {
        SearchParam param = new SearchParam();
        param.setKeyword("华为");
        param.setSort("skuPrice_desc");

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== P180 排序：skuPrice_desc =====");
        for (SkuEsModel product : result.getProduct()) {
            System.out.println("  " + product.getSkuPrice() + " -> " + product.getSkuTitle());
        }
        for (int i = 1; i < result.getProduct().size(); i++) {
            assertTrue(result.getProduct().get(i - 1).getSkuPrice()
                    .compareTo(result.getProduct().get(i).getSkuPrice()) >= 0);
        }
    }

    /**
     * 分页：pageNum=2，验证返回第 2 页数据。
     */
    @Test
    public void productSearchPage() {
        SearchParam param = new SearchParam();
        param.setKeyword("华为");
        param.setPageNum(2);

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== P180 分页：pageNum=2 =====");
        System.out.println("当前页：" + result.getPageNum() + "，总页数：" + result.getTotalPages());
        for (SkuEsModel product : result.getProduct()) {
            System.out.println("  skuId=" + product.getSkuId() + ", price=" + product.getSkuPrice());
        }
        assertEquals(Integer.valueOf(2), result.getPageNum());
    }

    /**
     * 高亮：keyword 命中后，标题应被前置/后置标签包裹。
     */
    @Test
    public void productSearchHighlight() {
        SearchParam param = new SearchParam();
        param.setKeyword("华为");

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== P180 高亮 =====");
        for (SkuEsModel product : result.getProduct()) {
            String title = product.getSkuTitle();
            System.out.println("  " + title);
            assertTrue(title.contains("<b style='color:red'>"));
        }
    }

    // ------------------------------------------------------------------
    // 六、P181 聚合分析测试
    // ------------------------------------------------------------------

    /**
     * 聚合：验证品牌、分类、属性三组聚合结果被正确解析到 SearchResult。
     */
    @Test
    public void productSearchAggregation() {
        SearchParam param = new SearchParam();
        param.setKeyword("华为");

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== P181 聚合分析 =====");

        System.out.println("--- 品牌 ---");
        for (SearchResult.BrandVo brand : result.getBrands()) {
            System.out.println("  " + brand.getBrandId() + " - " + brand.getBrandName()
                    + " - " + brand.getBrandImg());
        }
        assertFalse(result.getBrands().isEmpty());
        assertEquals("华为", result.getBrands().get(0).getBrandName());

        System.out.println("--- 分类 ---");
        for (SearchResult.CatalogVo catalog : result.getCatalogs()) {
            System.out.println("  " + catalog.getCatalogId() + " - " + catalog.getCatalogName());
        }
        assertFalse(result.getCatalogs().isEmpty());
        assertEquals("手机", result.getCatalogs().get(0).getCatalogName());

        System.out.println("--- 属性 ---");
        for (SearchResult.AttrVo attr : result.getAttrs()) {
            System.out.println("  " + attr.getAttrId() + " - " + attr.getAttrName()
                    + " - " + attr.getAttrValue());
        }
        assertFalse(result.getAttrs().isEmpty());
        assertTrue(result.getAttrs().stream().anyMatch(a -> "CPU品牌".equals(a.getAttrName())));
    }

    // ------------------------------------------------------------------
    // 七、P182 SearchResponse 分析&封装测试
    // ------------------------------------------------------------------

    /**
     * 验证 ES 响应被完整封装为 SearchResult：商品、分页、高亮及三组聚合。
     */
    @Test
    public void productSearchResultEncapsulation() {
        SearchParam param = new SearchParam();
        param.setKeyword("华为");

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== P182 SearchResult 封装 =====");
        System.out.println("total=" + result.getTotal()
                + ", pageNum=" + result.getPageNum()
                + ", totalPages=" + result.getTotalPages()
                + ", products=" + result.getProduct().size());

        assertEquals(Integer.valueOf(1), result.getPageNum());
        assertTrue(result.getTotal() > 0);
        int expectedPages = (int) (result.getTotal() / EsConstant.PRODUCT_PAGESIZE)
                + (result.getTotal() % EsConstant.PRODUCT_PAGESIZE == 0 ? 0 : 1);
        assertEquals(Integer.valueOf(expectedPages), result.getTotalPages());

        assertFalse(result.getProduct().isEmpty());
        assertTrue(result.getProduct().get(0).getSkuTitle().contains("<b style='color:red'>"));
        assertFalse(result.getBrands().isEmpty());
        assertFalse(result.getCatalogs().isEmpty());
        assertFalse(result.getAttrs().isEmpty());
    }

    // ------------------------------------------------------------------
    // 八、P183 验证结果封装正确性：无关键字时不触发高亮
    // ------------------------------------------------------------------

    /**
     * 不带 keyword 检索全部商品，标题应保持原始内容，不含高亮标签。
     */
    @Test
    public void productSearchNoKeyword() {
        SearchParam param = new SearchParam();
        param.setHasStock(1);

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== P183 无 keyword 检索 =====");
        System.out.println("命中总数：" + result.getTotal());
        assertFalse(result.getProduct().isEmpty());
        for (SkuEsModel product : result.getProduct()) {
            String title = product.getSkuTitle();
            System.out.println("  " + title);
            assertFalse(title.contains("<b style='color:red'>"));
        }
    }

    // ------------------------------------------------------------------
    // 九、P184 页面基本数据渲染测试
    // ------------------------------------------------------------------

    /**
     * 验证 list.html 能把 SearchResult 中的商品、品牌、分类、属性和高亮标题渲染出来。
     */
    @Test
    public void listPageRender() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        MvcResult mvcResult = mockMvc.perform(get("/list.html").param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn();

        String html = mvcResult.getResponse().getContentAsString();
        System.out.println("===== P184 页面渲染校验 =====");
        assertTrue(html.contains("HUAWEI Mate 30 Pro"));
        assertTrue(html.contains("<b style='color:red'>华为</b>"));
        assertTrue(html.contains("¥5799.0"));
        assertTrue(html.contains("CPU品牌"));
        assertTrue(html.contains("海思（Hisilicon）"));
        assertTrue(html.contains("手机"));
        assertFalse(html.contains("Apple iPhone 7 Plus"));
    }

    // ------------------------------------------------------------------
    // 十、P185 页面筛选条件渲染测试
    // ------------------------------------------------------------------

    /**
     * 验证品牌、分类、属性筛选链接都渲染成 searchProducts 调用；
     * 品牌/分类走替换（避免重复累加），attrs 传 forceAdd=true 保留多选追加。
     */
    @Test
    public void listPageFilterRender() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        MvcResult mvcResult = mockMvc.perform(get("/list.html").param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn();

        String html = StringEscapeUtils.unescapeHtml(
                mvcResult.getResponse().getContentAsString());
        System.out.println("===== P185 筛选条件渲染校验 =====");
        assertTrue(html.contains("function searchProducts(name, value, forceAdd)"));
        assertTrue(html.contains("replaceParamVal(location.href, name, value, forceAdd === true)"));
        assertTrue(html.contains("searchProducts('brandId',"));
        assertTrue(html.contains("searchProducts('catalog3Id',"));
        assertTrue(html.contains("searchAttr('15','海思（Hisilicon）')"));
        assertTrue(html.contains("searchAttr('16','HUAWEI Kirin 970')"));
        assertTrue(html.contains("function searchAttr(attrId, value)"));
    }

    // ------------------------------------------------------------------
    // 十一、P186 页面分页数据渲染测试
    // ------------------------------------------------------------------

    /**
     * 验证检索结果封装出 1..总页数的页码导航集合。
     */
    @Test
    public void productSearchPageNavs() {
        SearchParam param = new SearchParam();
        param.setKeyword("华为");

        SearchResult result = mallSearchService.search(param);
        System.out.println("===== P186 页码导航封装 =====");
        System.out.println("totalPages=" + result.getTotalPages()
                + ", pageNavs=" + result.getPageNavs());

        assertFalse(result.getPageNavs().isEmpty());
        assertEquals(Integer.valueOf(result.getTotalPages()),
                Integer.valueOf(result.getPageNavs().size()));
        assertEquals(Integer.valueOf(1), result.getPageNavs().get(0));
    }

    /**
     * 验证 list.html 渲染出分页条（页码、总页数）及分页/搜索跳转脚本。
     */
    @Test
    public void listPagePaginationRender() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        MvcResult mvcResult = mockMvc.perform(get("/list.html").param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn();

        String html = StringEscapeUtils.unescapeHtml(
                mvcResult.getResponse().getContentAsString());
        System.out.println("===== P186 分页渲染校验 =====");
        assertTrue(html.contains("class=\"page_a\""));
        assertTrue(html.contains("pn=\"1\""));
        assertTrue(html.contains("pn=\"2\""));
        assertTrue(html.contains("pn=\"4\""));
        assertFalse(html.contains("上一页"));
        assertFalse(html.contains(">首页</a>"));
        assertTrue(html.contains("下一页"));
        assertTrue(html.contains(">尾页</a>"));
        assertTrue(html.contains("共<b id=\"totalPages\">4</b>页"));
        assertTrue(html.contains("function replaceParamVal(url, paramName, replaceVal, forceAdd)"));
        assertTrue(html.contains("$(\".page_a\").click"));
        assertTrue(html.contains("function searchByKeyword()"));
        assertTrue(html.contains("id=\"keywordInput\""));
        assertTrue(html.contains("value=\"华为\""));
        assertTrue(html.contains("id=\"pageSubmit\""));
        assertTrue(html.contains("class=\"page_input\""));
        assertTrue(html.contains("$(\"#pageSubmit\").click"));
    }

    /**
     * 验证中间页同时渲染首页、上一页、下一页、尾页，且首页 pn=1、尾页 pn=总页数。
     */
    @Test
    public void listPageFirstLastRender() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        MvcResult mvcResult = mockMvc.perform(get("/list.html")
                        .param("keyword", "华为")
                        .param("pageNum", "2"))
                .andExpect(status().isOk())
                .andReturn();

        String html = StringEscapeUtils.unescapeHtml(
                mvcResult.getResponse().getContentAsString());
        System.out.println("===== 首页/尾页渲染校验 =====");
        assertTrue(html.contains(">首页</a>"));
        assertTrue(html.contains(">尾页</a>"));
        assertTrue(html.contains("上一页"));
        assertTrue(html.contains("下一页"));
        assertTrue(html.contains("pn=\"1\""));
        assertTrue(html.contains("pn=\"4\""));
    }

    // ------------------------------------------------------------------
    // 十二、P187 页面排序功能测试
    // ------------------------------------------------------------------

    /**
     * 验证排序按钮渲染：无 sort 参数时综合排序默认高亮，且绑定了按 desc 类切换升降序的跳转脚本。
     */
    @Test
    public void listPageSortRender() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        MvcResult mvcResult = mockMvc.perform(get("/list.html").param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn();

        String html = StringEscapeUtils.unescapeHtml(
                mvcResult.getResponse().getContentAsString());
        System.out.println("===== P187 排序按钮渲染校验 =====");
        assertTrue(html.contains("sort=\"hotScore\""));
        assertTrue(html.contains("sort=\"saleCount\""));
        assertTrue(html.contains("sort=\"skuPrice\""));
        assertTrue(html.contains("color:#FFF;border-color:#e4393c;background:#e4393c"));
        assertTrue(html.contains("$(\".sort_a\").click"));
        assertTrue(html.contains("sort = $(this).hasClass(\"desc\") ? sort + \"_asc\" : sort + \"_desc\""));
    }

    /**
     * 验证 P188 排序字段回显：按 URL 的 sort 参数在服务端渲染出高亮样式、desc 类与升降序箭头。
     */
    @Test
    public void listPageSortFieldEcho() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        // 价格降序：价格按钮高亮、带 desc 类和下箭头
        String html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html")
                        .param("keyword", "华为")
                        .param("sort", "skuPrice_desc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        System.out.println("===== P188 排序字段回显校验 =====");
        assertTrue(html.contains("class=\"sort_a desc\""));
        assertTrue(html.contains("价格↓"));
        assertTrue(html.contains("sort=\"skuPrice\""));

        // 价格升序：上箭头，无 desc 类
        html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html")
                        .param("keyword", "华为")
                        .param("sort", "skuPrice_asc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertTrue(html.contains("价格↑"));
        assertFalse(html.contains("价格↓"));

        // 销量降序：下箭头渲染在销量按钮上
        html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html")
                        .param("keyword", "华为")
                        .param("sort", "saleCount_desc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertTrue(html.contains("销量↓"));
    }

    // ------------------------------------------------------------------
    // 十三、P189 页面价格区间搜索测试
    // ------------------------------------------------------------------

    /**
     * 验证价格区间输入框与确定按钮，且按 skuPrice 参数回显上下限。
     */
    @Test
    public void listPagePriceRangeRender() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        String html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html")
                        .param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        System.out.println("===== P189 价格区间渲染校验 =====");
        assertTrue(html.contains("id=\"skuPriceFrom\""));
        assertTrue(html.contains("id=\"skuPriceTo\""));
        assertTrue(html.contains("id=\"skuPriceSearchBtn\""));
        assertTrue(html.contains("var query = from + \"_\" + to;"));
        assertTrue(html.contains("replaceParamVal(location.href, \"skuPrice\", query, false)"));
        // 搜索框改为替换 keyword，避免重复拼接
        assertTrue(html.contains("replaceParamVal(location.href, \"keyword\", $(\"#keywordInput\").val(), false)"));

        // skuPrice=5000_6000：上下限分别回显到两个输入框
        html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html")
                        .param("keyword", "华为")
                        .param("skuPrice", "5000_6000"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertTrue(html.contains("value=\"5000\""));
        assertTrue(html.contains("value=\"6000\""));
    }

    /**
     * 验证仅显示有货勾选框按 hasStock 参数回显选中状态。
     */
    @Test
    public void listPageHasStockRender() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        String html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html")
                        .param("keyword", "华为")
                        .param("hasStock", "1"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        System.out.println("===== P189 有货回显校验 =====");
        assertTrue(html.contains("id=\"showHasStock\" type=\"checkbox\" checked=\"checked\""));
        assertTrue(html.contains("$(this).prop(\"checked\")"));
        assertTrue(html.contains("hasStock=[^&]*"));

        // 未带 hasStock 参数时不勾选
        html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html")
                        .param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertFalse(html.contains("id=\"showHasStock\" type=\"checkbox\" checked=\"checked\""));
    }

    // ------------------------------------------------------------------
    // 十四、P190 面包屑导航测试
    // ------------------------------------------------------------------

    /**
     * 验证带 attrs 筛选条件时构建面包屑导航数据，并在页面渲染出属性名、值与取消链接。
     */
    @Test
    public void listPageBreadcrumbNav() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        // MockMvc 不对 URL 中的 %XX 解码，直接用中文模拟容器解码后的查询串
        String html = StringEscapeUtils.unescapeHtml(mockMvc.perform(
                        get("/list.html?keyword=华为&attrs=15_海思（Hisilicon）"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        System.out.println("===== P190 面包屑导航校验 =====");
        assertTrue(html.contains("已选条件："));
        assertTrue(html.contains("CPU品牌"));
        assertTrue(html.contains("海思（Hisilicon）"));
        assertTrue(html.contains("✕"));
        // 取消链接应去掉当前 attrs 条件，只保留编码后的 keyword
        assertTrue(html.contains("href=\"/list.html?keyword=%E5%8D%8E%E4%B8%BA\""));
        assertFalse(html.contains("href=\"/list.html?keyword=%E5%8D%8E%E4%B8%BA&attrs="));

        // 未带筛选条件时不渲染面包屑
        html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html").param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertFalse(html.contains("已选条件："));
    }

    /**
     * P191 URL 编码问题：属性值含空格时浏览器编码为 %20，Java URLEncoder 编为 +，
     * 需统一为 %20 才能从查询串中正确移除该筛选条件。
     */
    @Test
    public void listPageBreadcrumbNavUrlEncoding() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        String html = StringEscapeUtils.unescapeHtml(mockMvc.perform(
                        get("/list.html?keyword=华为&attrs=16_HUAWEI%20Kirin%20970"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        System.out.println("===== P191 空格编码回显校验 =====");
        assertTrue(html.contains("已选条件："));
        // MockMvc 不解码 %20，真实浏览器会解码为空格，这里只校验属性项已生成
        assertTrue(html.contains("HUAWEI"));
        // 核心：含空格编码的 attrs 条件被正确移除，link 只保留编码后的 keyword
        assertTrue(html.contains("href=\"/list.html?keyword=%E5%8D%8E%E4%B8%BA\""));
        assertFalse(html.contains("attrs=16_HUAWEI"));
    }

    /**
     * P192 条件筛选联动：选中的品牌/属性上到面包屑后，从下方筛选列表中隐藏。
     */
    @Test
    public void listPageFilterLinkage() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();

        // 选中品牌：品牌上到面包屑，品牌筛选区隐藏，取消链接移除 brandId
        String html = StringEscapeUtils.unescapeHtml(mockMvc.perform(
                        get("/list.html?keyword=华为&brandId=9"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        System.out.println("===== P192 条件筛选联动校验 =====");
        assertTrue(html.contains("已选条件："));
        assertTrue(html.contains(">品牌</span>"));
        assertFalse(html.contains("<span>品牌：</span>"));
        assertTrue(html.contains("href=\"/list.html?keyword=%E5%8D%8E%E4%B8%BA\""));

        // 未选品牌时品牌筛选区正常显示
        html = StringEscapeUtils.unescapeHtml(mockMvc.perform(get("/list.html").param("keyword", "华为"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertTrue(html.contains("<span>品牌：</span>"));

        // 选中 CPU 品牌属性后，该属性筛选区隐藏
        html = StringEscapeUtils.unescapeHtml(mockMvc.perform(
                        get("/list.html?keyword=华为&attrs=15_海思（Hisilicon）"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertFalse(html.contains("CPU品牌："));
        assertTrue(html.contains(">CPU品牌</span>:<span>"));
    }

    /**
     * 执行检索并打印 DSL、命中数与前几条结果。
     */
    private SearchResponse execute(String title, SearchSourceBuilder sourceBuilder) throws IOException {
        SearchRequest searchRequest = new SearchRequest("bank");
        searchRequest.source(sourceBuilder);

        SearchResponse response = client.search(searchRequest, GulimallElasticSearchConfig.COMMON_OPTIONS);

        System.out.println("===== " + title + " =====");
        System.out.println("DSL: " + sourceBuilder);
        System.out.println("命中数：" + response.getHits().getTotalHits().value);
        SearchHit[] hits = response.getHits().getHits();
        int show = Math.min(hits.length, 5);
        for (int i = 0; i < show; i++) {
            System.out.println("  " + hits[i].getSourceAsString());
        }
        if (hits.length > show) {
            System.out.println("  ... 其余 " + (hits.length - show) + " 条省略");
        }
        System.out.println();
        return response;
    }

    @Data
    static class User {
        private String userName;
        private Integer age;
        private String gender;
    }

    @Data
    static class Account {
        private int account_number;
        private int balance;
        private String firstname;
        private String lastname;
        private String age;
        private String gender;
        private String address;
        private String employer;
        private String email;
        private String city;
        private String state;
    }

}
