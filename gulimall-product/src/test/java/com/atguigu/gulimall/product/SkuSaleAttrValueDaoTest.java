package com.atguigu.gulimall.product;

import com.atguigu.gulimall.product.dao.SkuSaleAttrValueDao;
import com.atguigu.gulimall.product.vo.SkuItemSaleAttrVo;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.List;

/**
 * 验证 spu 销售属性组合查询：按属性分组并去重拼接所有可选值
 */
@RunWith(SpringRunner.class)
@SpringBootTest
public class SkuSaleAttrValueDaoTest {

    @Autowired
    private SkuSaleAttrValueDao skuSaleAttrValueDao;

    @Test
    public void testGetSaleAttrsBySpuId() {
        List<SkuItemSaleAttrVo> saleAttrs = skuSaleAttrValueDao.getSaleAttrsBySpuId(13L);
        System.out.println("13 号 spu 的销售属性组合：" + saleAttrs);
    }
}
