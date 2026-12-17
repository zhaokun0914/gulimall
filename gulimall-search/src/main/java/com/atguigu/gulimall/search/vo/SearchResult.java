package com.atguigu.gulimall.search.vo;

import com.atguigu.common.to.es.SkuEsModel;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 封装检索结果，返回给页面渲染的所有信息。
 */
@Data
public class SearchResult {

    /**
     * 查询到的所有商品信息
     */
    private List<SkuEsModel> product;

    /**
     * 分页信息
     */
    private Integer pageNum;
    private Long total;
    private Integer totalPages;
    private List<Integer> pageNavs;

    /**
     * 当前查询到的结果，所有涉及到的品牌
     */
    private List<BrandVo> brands;

    /**
     * 当前查询到的结果，所有涉及到的属性
     */
    private List<AttrVo> attrs;

    /**
     * 当前查询到的结果，所有涉及到的分类
     */
    private List<CatalogVo> catalogs;

    /**
     * P190 面包屑导航：选中的筛选属性，点击可取消对应筛选条件
     */
    private List<NavVo> navs;

    /**
     * P192 条件筛选联动：已被选中的属性 id，页面据此隐藏对应属性筛选区
     */
    private List<Long> attrIds = new ArrayList<>();

    @Data
    public static class BrandVo {
        private Long brandId;
        private String brandName;
        private String brandImg;
    }

    @Data
    public static class AttrVo {
        private Long attrId;
        private String attrName;
        private List<String> attrValue;
    }

    @Data
    public static class CatalogVo {
        private Long catalogId;
        private String catalogName;
    }

    /**
     * 面包屑项：属性名 + 选中的属性值 + 取消该筛选后跳转的地址
     */
    @Data
    public static class NavVo {
        private String navName;
        private String navValue;
        private String link;
    }
}
