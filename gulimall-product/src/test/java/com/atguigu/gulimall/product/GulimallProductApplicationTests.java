package com.atguigu.gulimall.product;

import com.atguigu.gulimall.product.entity.BrandEntity;
import com.atguigu.gulimall.product.service.BrandService;
import com.atguigu.gulimall.product.service.SkuInfoService;
import com.atguigu.gulimall.product.vo.SkuItemVo;
import org.junit.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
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

    @Autowired
    RedissonClient redissonClient;

    @Autowired
    SkuInfoService skuInfoService;

    /**
     * 商品详情异步编排：验证 sku 详情各项数据并行查询后合并完整
     */
    @Test
    public void itemTest() throws Exception {
        SkuItemVo item = skuInfoService.item(1L);
        System.out.println(item);
    }

    /**
     * 整合 Redisson：验证 RedissonClient 注入成功，并测试可重入锁 lock/unlock。
     */
    @Test
    public void testRedisson() throws InterruptedException {
        System.out.println("RedissonClient: " + redissonClient);
        // 只要锁名字相同，拿到的就是同一把锁
        RLock lock = redissonClient.getLock("my-lock");
        // 阻塞式加锁，默认 30s，Redisson 自动续期
        lock.lock();
        try {
            System.out.println("加锁成功，执行业务..." + Thread.currentThread().getId());
            Thread.sleep(3000);
        } finally {
            System.out.println("释放锁...");
            lock.unlock();
        }
    }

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
