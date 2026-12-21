package com.atguigu.gulimall.product;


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

        // 2. 线程池创建后立即启动监控，每 1 秒采样一次
        ThreadPoolMonitorTask monitor = new ThreadPoolMonitorTask(executor, "biz-pool", 1);
        monitor.start();

        AtomicInteger taskNo = new AtomicInteger(0);
        AtomicInteger rejected = new AtomicInteger(0);

        try {
            // 3. 提交 20 个耗时任务，观察初始行为：4 个执行、5 个入队、其余被拒绝
            submitTasks(executor, 20, 1500, taskNo, rejected);
            System.out.println("已提交 20 个任务，被拒绝 " + rejected.get() + " 个");

            Thread.sleep(1200);
            System.out.println("\n=== 初始状态（满载：核心+队列+最大线程都已用上，部分任务被拒绝） ===");
            printStats(executor, "初始");

            // 4. 动态调大核心线程数和最大线程数
            // 注意调整顺序：先保证 maximumPoolSize >= 新的 corePoolSize
            executor.setMaximumPoolSize(8);   // 先扩容上限
            executor.setCorePoolSize(6);      // 再扩大核心数，线程池会按需补线程
            executor.setKeepAliveTime(2L, TimeUnit.SECONDS); // 演示用，缩短空闲回收时间

            // 再提交一批任务，触发线程池按新参数扩容
            rejected.set(0);
            submitTasks(executor, 6, 1500, taskNo, rejected);
            System.out.println("\n已追加提交 6 个任务，被拒绝 " + rejected.get() + " 个");

            Thread.sleep(1200);
            System.out.println("\n=== 调大参数后（最大线程数扩到 8） ===");
            printStats(executor, "调大后");

            // 5. 动态调小核心线程数
            executor.setCorePoolSize(3);
            System.out.println("\n=== 调小核心线程数为 3，等待任务执行完、多余空闲线程按 keepAlive 回收 ===");

            // 等待队列中任务执行完 + 超出新 core 的空闲线程在 2s keepAlive 后被回收
            Thread.sleep(4500);
            printStats(executor, "调小后");

            // 6. 优雅关闭
            executor.shutdown();
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
            System.out.println("\n=== 关闭后 ===");
            printStats(executor, "关闭后");
        } finally {
            // 无论演示是否异常，都要关闭线程池和监控调度器
            if (!executor.isShutdown()) {
                executor.shutdownNow();
            }
            monitor.stop();
        }
    }

    /**
     * 提交一批耗时任务，并统计被拒绝的任务数
     */
    private static void submitTasks(ThreadPoolExecutor executor, int count, long taskMillis,
                                    AtomicInteger taskNo, AtomicInteger rejected) {
        for (int i = 0; i < count; i++) {
            try {
                executor.execute(() -> {
                    int no = taskNo.incrementAndGet();
                    try {
                        Thread.sleep(taskMillis); // 模拟业务耗时
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    System.out.println("task-" + no + " done by " + Thread.currentThread().getName());
                });
            } catch (RejectedExecutionException e) {
                rejected.incrementAndGet();
            }
        }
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
    private final long intervalSeconds;
    private final ScheduledExecutorService scheduler;

    public ThreadPoolMonitorTask(ThreadPoolExecutor executor, String poolName) {
        this(executor, poolName, 1);
    }

    public ThreadPoolMonitorTask(ThreadPoolExecutor executor, String poolName, long intervalSeconds) {
        this.executor = executor;
        this.poolName = poolName;
        this.intervalSeconds = intervalSeconds;
        // 监控线程设为 daemon，避免忘记 stop 时阻止 JVM 退出
        this.scheduler = Executors.newSingleThreadScheduledExecutor(
                new NamedThreadFactory("pool-monitor", true));
    }

    public void start() {
        scheduler.scheduleAtFixedRate(this::collect, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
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
