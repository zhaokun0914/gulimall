package com.atguigu.gulimall.search;

import org.apache.lucene.util.NamedThreadFactory;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ThreadPoolDynamicDemo {

    public static void main(String[] args) throws Exception {

        // 1. 创建线程池：核心 2，最大 4，有界队列 5
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                2,
                4,
                60L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(5),
                new NamedThreadFactory("biz-pool"),
                new ThreadPoolExecutor.AbortPolicy()
        );

        // 2. 提交 20 个耗时任务，观察初始行为
        AtomicInteger counter = new AtomicInteger();
        for (int i = 0; i < 20; i++) {
            try {
                executor.execute(() -> {
                    int no = counter.incrementAndGet();
                    try {
                        Thread.sleep(3000); // 模拟业务耗时
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    System.out.println("task-" + no + " done by " + Thread.currentThread().getName());
                });
            } catch (RejectedExecutionException e) {
                System.out.println("task rejected");
            }
        }


        ThreadPoolMonitorTask threadPoolMonitorTask = new ThreadPoolMonitorTask(executor, "测试的");
        threadPoolMonitorTask.start();

        Thread.sleep(500);
        System.out.println("\n=== 初始状态 ===");
        printStats(executor, "初始");

        // 3. 动态调大核心线程数和最大线程数
        // 注意调整顺序：先保证 maximumPoolSize >= 新的 corePoolSize
        executor.setMaximumPoolSize(8);   // 先扩容上限
        executor.setCorePoolSize(6);      // 再扩大核心数，线程池会按需补线程
        executor.setKeepAliveTime(30L, TimeUnit.SECONDS); // 缩短空闲回收时间

        Thread.sleep(500);
        System.out.println("\n=== 调大参数后 ===");
        printStats(executor, "调大后");

        // 4. 动态调小核心线程数
        executor.setCorePoolSize(3);      // 空闲线程会被回收
        Thread.sleep(500);
        System.out.println("\n=== 调小核心线程数后 ===");
        printStats(executor, "调小后");

        // 5. 优雅关闭
        executor.shutdown();
        if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
            executor.shutdownNow();
        }
        System.out.println("\n=== 关闭后 ===");
        printStats(executor, "关闭后");
        threadPoolMonitorTask.stop();
    }

    /**
     * 打印线程池关键指标
     */
    public static void printStats(ThreadPoolExecutor executor, String tag) {
        System.out.printf(
                "[%s] core=%d, max=%d, keepAlive=%ds, poolSize=%d, active=%d, " +
                "queueSize=%d, queueRemaining=%d, largestPoolSize=%d, " +
                "completedTaskCount=%d, taskCount=%d, isShutdown=%s, isTerminated=%s%n",
                tag,
                executor.getCorePoolSize(),
                executor.getMaximumPoolSize(),
                executor.getKeepAliveTime(TimeUnit.SECONDS),
                executor.getPoolSize(),
                executor.getActiveCount(),
                executor.getQueue().size(),
                executor.getQueue().remainingCapacity(),
                executor.getLargestPoolSize(),
                executor.getCompletedTaskCount(),
                executor.getTaskCount(),
                executor.isShutdown(),
                executor.isTerminated()
        );
    }
}

class ThreadPoolMonitorTask {

    private final ThreadPoolExecutor executor;
    private final String poolName;
    private final ScheduledExecutorService scheduler;

    public ThreadPoolMonitorTask(ThreadPoolExecutor executor, String poolName) {
        this.executor = executor;
        this.poolName = poolName;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(
                new NamedThreadFactory("pool-monitor"));
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::collect, 2, 2, TimeUnit.SECONDS);
    }

    public void stop() {
        scheduler.shutdownNow();
    }

    private void collect() {
        try {
            int core = executor.getCorePoolSize();
            int max = executor.getMaximumPoolSize();
            int poolSize = executor.getPoolSize();
            int active = executor.getActiveCount();
            int queueSize = executor.getQueue().size();
            int queueRemaining = executor.getQueue().remainingCapacity();
            long completed = executor.getCompletedTaskCount();
            long total = executor.getTaskCount();
            int largest = executor.getLargestPoolSize();

            // 关键告警判定
            boolean queueNearlyFull = queueRemaining == 0 && queueSize > 0;
            boolean threadsNearlyFull = poolSize >= max;
            boolean highActiveRatio = max > 0 && active * 100 / max >= 80;

            System.out.printf(
                    "[MONITOR][%s] core=%d max=%d pool=%d active=%d " +
                            "queue=%d/%d largest=%d completed=%d total=%d " +
                            "queueFull=%s threadsFull=%s highActive=%s%n",
                    poolName, core, max, poolSize, active,
                    queueSize, queueSize + queueRemaining,
                    largest, completed, total,
                    queueNearlyFull, threadsNearlyFull, highActiveRatio
            );

            // 这里可以替换成真实的指标上报：
            // meterRegistry.gauge("threadpool.pool.size", poolSize);
            // meterRegistry.gauge("threadpool.active.count", active);
            // meterRegistry.gauge("threadpool.queue.size", queueSize);
            // 或者写到 Prometheus 的 Gauge / 日志 / 告警系统

        } catch (Exception e) {
            // 监控本身不能影响业务线程池
            e.printStackTrace();
        }
    }
}