package com.example.dpd1;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

/** Tags are deliberately bounded: never tag a metric with BOID, filename, or file hash. */
@Component
public class Dpd1Metrics {
    private final MeterRegistry registry;
    private final AtomicReference<ThreadPoolExecutor> executor=new AtomicReference<>();
    public Dpd1Metrics(MeterRegistry registry) {
        this.registry=registry;
        Gauge.builder("dpd1.queue.size",executor,e->{ ThreadPoolExecutor p=e.get(); return p==null?0:p.getQueue().size(); }).register(registry);
        Gauge.builder("dpd1.workers.active",executor,e->{ ThreadPoolExecutor p=e.get(); return p==null?0:p.getActiveCount(); }).register(registry);
        registry.counter("dpd1.poll.errors");
        registry.counter("dpd1.batch.retries");
        registry.counter("dpd1.stream.retries");
        registry.counter("dpd1.caller.runs");
        registry.counter("dpd1.blocks.handled");
        registry.counter("dpd1.blocks.rejected");
    }
    public void bind(ThreadPoolExecutor pool) { executor.set(pool); }
    public void unbind(ThreadPoolExecutor pool) { executor.compareAndSet(pool,null); }
    public void pollError() { registry.counter("dpd1.poll.errors").increment(); }
    public void retryBatch() { registry.counter("dpd1.batch.retries").increment(); }
    public void retryStream() { registry.counter("dpd1.stream.retries").increment(); }
    public void callerRuns() { registry.counter("dpd1.caller.runs").increment(); }
    public void fileResult(String status,long started) {
        registry.counter("dpd1.file.results","status",status).increment();
        registry.timer("dpd1.file.duration","status",status).record(System.nanoTime()-started,TimeUnit.NANOSECONDS);
    }
    public void batchResult(String status,long started,List<Dpd1Reader.Record> records) {
        registry.counter("dpd1.batch.results","status",status).increment();
        registry.timer("dpd1.batch.duration","status",status).record(System.nanoTime()-started,TimeUnit.NANOSECONDS);
        if (status.equals("committed")) {
            registry.counter("dpd1.blocks.handled").increment(records.size());
            registry.counter("dpd1.blocks.rejected").increment(records.stream().filter(r->r.error!=null).count());
        }
    }
}
