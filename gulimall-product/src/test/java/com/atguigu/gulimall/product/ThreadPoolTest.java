package com.atguigu.gulimall.product;

import lombok.extern.slf4j.Slf4j;
import org.junit.Test;

import java.util.concurrent.*;

/**
 * P193、商城业务-异步-异步复习
 * P194、商城业务-异步-线程池详解
 */
@Slf4j
public class ThreadPoolTest {

    /**
     * P193 异步复习：创建异步任务的几种方式
     */
    @Test
    public void testAsyncCreate() throws Exception {
        // 1. 继承 Thread
        Thread thread = new Thread(() -> log.info("继承 Thread 方式，线程：{}", Thread.currentThread().getName()));
        thread.start();

        // 2. 实现 Runnable
        new Thread(new Runnable() {
            @Override
            public void run() {
                log.info("实现 Runnable 方式，线程：{}", Thread.currentThread().getName());
            }
        }).start();

        // 3. 实现 Callable，配合 FutureTask 获取返回值
        FutureTask<Integer> futureTask = new FutureTask<>(() -> {
            log.info("实现 Callable 方式，线程：{}", Thread.currentThread().getName());
            return 10 / 2;
        });
        new Thread(futureTask).start();
        log.info("Callable 返回结果：{}", futureTask.get());

        // 4. 线程池（下面 testThreadPool 详细演示）
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<String> future = pool.submit(() -> {
            log.info("线程池方式，线程：{}", Thread.currentThread().getName());
            return "ok";
        });
        log.info("线程池返回结果：{}", future.get());
        pool.shutdown();
    }

    /**
     * P194 线程池详解：Executors 提供的四种常见线程池
     * 底层都是 new ThreadPoolExecutor(...)
     */
    @Test
    public void testExecutors() throws Exception {
        // 1. 固定大小线程池：核心线程数 = 最大线程数，队列无界
        ExecutorService fixedPool = Executors.newFixedThreadPool(10);
        // 2. 缓存线程池：核心线程数 0，最大线程数 Integer.MAX_VALUE，空闲 60s 回收
        ExecutorService cachedPool = Executors.newCachedThreadPool();
        // 3. 定时任务线程池：支持延时/周期任务
        ScheduledExecutorService scheduledPool = Executors.newScheduledThreadPool(10);
        // 4. 单线程线程池：保证任务按提交顺序串行执行
        ExecutorService singlePool = Executors.newSingleThreadExecutor();

        fixedPool.execute(() -> log.info("固定大小线程池，线程：{}", Thread.currentThread().getName()));
        cachedPool.execute(() -> log.info("缓存线程池，线程：{}", Thread.currentThread().getName()));
        scheduledPool.schedule(() -> log.info("定时线程池，线程：{}", Thread.currentThread().getName()), 1, TimeUnit.SECONDS);
        singlePool.execute(() -> log.info("单线程线程池，线程：{}", Thread.currentThread().getName()));

        fixedPool.shutdown();
        cachedPool.shutdown();
        scheduledPool.shutdown();
        singlePool.shutdown();
        fixedPool.awaitTermination(5, TimeUnit.SECONDS);
        cachedPool.awaitTermination(5, TimeUnit.SECONDS);
        scheduledPool.awaitTermination(5, TimeUnit.SECONDS);
        singlePool.awaitTermination(5, TimeUnit.SECONDS);
    }

    /**
     * P194 线程池详解：ThreadPoolExecutor 七个参数
     */
    @Test
    public void testThreadPoolExecutor() throws Exception {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                2,                                              // 1. corePoolSize：核心线程数，一直保留
                4,                                              // 2. maximumPoolSize：最大线程数
                60L,                                            // 3. keepAliveTime：非核心线程空闲存活时间
                TimeUnit.SECONDS,                               // 4. unit：存活时间单位
                new ArrayBlockingQueue<>(5),                    // 5. workQueue：任务阻塞队列
                Executors.defaultThreadFactory(),               // 6. threadFactory：线程工厂
                new ThreadPoolExecutor.AbortPolicy()            // 7. handler：拒绝策略
        );

        // 任务执行流程：
        // 核心线程未满 -> 新建核心线程执行
        // 核心线程已满 -> 放入阻塞队列
        // 队列已满 -> 新建非核心线程执行
        // 达到最大线程数且队列已满 -> 执行拒绝策略
        for (int i = 0; i < 10; i++) {
            int finalI = i;
            try {
                executor.execute(() -> {
                    log.info("任务 {} 开始，线程：{}", finalI, Thread.currentThread().getName());
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            } catch (RejectedExecutionException e) {
                // 达到最大线程数且队列已满，触发 AbortPolicy 拒绝策略
                log.info("任务 {} 被拒绝：{}", finalI, e.getMessage());
            }
        }

        executor.shutdown();
        executor.awaitTermination(10, TimeUnit.SECONDS);
    }
}
