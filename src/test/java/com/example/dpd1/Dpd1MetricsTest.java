package com.example.dpd1;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Dpd1MetricsTest {
    @Test void countsHandledBlocksOnlyAfterCommittedResult() {
        SimpleMeterRegistry registry=new SimpleMeterRegistry();
        try {
            Dpd1Metrics metrics=new Dpd1Metrics(registry);
            Dpd1Reader.Record good=new Dpd1Reader.Record();
            Dpd1Reader.Record bad=new Dpd1Reader.Record(); bad.error="invalid";
            metrics.batchResult("failed",System.nanoTime(),List.of(good,bad));
            assertEquals(0,registry.get("dpd1.blocks.handled").counter().count());
            metrics.retryBatch();
            metrics.batchResult("committed",System.nanoTime(),List.of(good,bad));
            assertEquals(2,registry.get("dpd1.blocks.handled").counter().count());
            assertEquals(1,registry.get("dpd1.blocks.rejected").counter().count());
            assertEquals(1,registry.get("dpd1.batch.retries").counter().count());
            assertEquals(1,registry.get("dpd1.batch.duration").tag("status","committed").timer().count());
            metrics.fileResult("completed",System.nanoTime());
            assertEquals(1,registry.get("dpd1.file.results").tag("status","completed").counter().count());
            assertTrue(registry.getMeters().stream().flatMap(m->m.getId().getTags().stream())
                .allMatch(t->t.getKey().equals("status")));
        } finally { registry.close(); }
    }
    @Test void gaugesReturnToZeroWhenExecutorIsReleased() {
        SimpleMeterRegistry registry=new SimpleMeterRegistry();
        try {
            Dpd1Metrics metrics=new Dpd1Metrics(registry);
            ThreadPoolExecutor workers=new ThreadPoolExecutor(4,4,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(4));
            try {
                workers.getQueue().add(()->{}); metrics.bind(workers);
                assertEquals(1,registry.get("dpd1.queue.size").gauge().value());
                metrics.unbind(workers);
                assertEquals(0,registry.get("dpd1.queue.size").gauge().value());
                assertEquals(0,registry.get("dpd1.workers.active").gauge().value());
            } finally { workers.shutdownNow(); }
        } finally { registry.close(); }
    }
}
