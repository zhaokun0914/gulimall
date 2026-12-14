package com.atguigu.gulimall.product;

import com.atguigu.gulimall.product.entity.BrandEntity;
import com.atguigu.gulimall.product.service.BrandService;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.UUID;

@RunWith(SpringRunner.class)
@SpringBootTest
public class GulimallProductApplicationTests {

    @Autowired
    BrandService service;

    @Autowired
    StringRedisTemplate stringRedisTemplate;

    /**
     * 整合 Redis：使用 StringRedisTemplate 读写字符串
     */
    @Test
    public void testStringRedisTemplate() {
        ValueOperations<String, String> ops = stringRedisTemplate.opsForValue();
        // 保存数据
        ops.set("hello", "world_" + UUID.randomUUID().toString());
        // 查询数据
        System.out.println("之前保存的数据：" + ops.get("hello"));
    }

    @Test
    public void contextLoads() {

//        BrandEntity brand = new BrandEntity();
//        brand.setName("华为");
//        service.save(brand);

        BrandEntity byId = service.getById(15);
        System.out.println(byId);

        byId.setDescript("华为为");
        service.updateById(byId);

    }

}
