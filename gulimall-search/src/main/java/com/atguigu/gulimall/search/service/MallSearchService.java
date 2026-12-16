package com.atguigu.gulimall.search.service;

import com.atguigu.gulimall.search.vo.SearchParam;
import com.atguigu.gulimall.search.vo.SearchResult;

/**
 * 商城检索服务
 */
public interface MallSearchService {

    /**
     * 按页面的检索条件查询商品
     *
     * @param param 由 Spring MVC 自动封装的页面检索参数
     * @return 检索结果
     */
    SearchResult search(SearchParam param);
}
