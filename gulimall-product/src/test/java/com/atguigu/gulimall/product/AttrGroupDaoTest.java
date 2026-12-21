package com.atguigu.gulimall.product;

import com.atguigu.gulimall.product.dao.AttrGroupDao;
import com.atguigu.gulimall.product.vo.SpuItemAttrGroupVo;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.List;

/**
 * 验证 spu 规格参数（属性分组 + 属性值）的自定义 SQL 封装
 */
@RunWith(SpringRunner.class)
@SpringBootTest
public class AttrGroupDaoTest {

    @Autowired
    private AttrGroupDao attrGroupDao;

    @Test
    public void testGetAttrGroupWithAttrsBySpuId() {
        // 13 号商品属于 225（手机）分类
        List<SpuItemAttrGroupVo> groups = attrGroupDao.getAttrGroupWithAttrsBySpuId(13L, 225L);
        System.out.println("13 号 spu 的规格参数：" + groups);

        // 不存在的商品应返回空集合
        List<SpuItemAttrGroupVo> empty = attrGroupDao.getAttrGroupWithAttrsBySpuId(100L, 225L);
        System.out.println("100 号 spu 的规格参数：" + empty);
    }
}
