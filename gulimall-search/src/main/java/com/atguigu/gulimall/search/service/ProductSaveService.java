package com.atguigu.gulimall.search.service;

import com.atguigu.common.to.es.SkuEsModel;

import java.io.IOException;
import java.util.List;

/**
 * 商品数据保存到 ES
 */
public interface ProductSaveService {

    /**
     * 商品上架：将 SKU 数据批量保存到 ES
     *
     * @return true 表示批量保存中存在失败项
     */
    boolean productStatusUp(List<SkuEsModel> skuEsModels) throws IOException;
}
