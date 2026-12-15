package vn.hutech.fooddelivery.tracking;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RouteReuseTest {
    @Test void twoConcurrentClientsShareOneCallAndNoErrorIsCached() throws Exception {
        var cache = new RouteReuse();
        var quota = new TrackingRouteQuota(new TestRouteBudget());
        var scope = new TrackingRouteQuota.Scope(1,2,3,"car",new RoutePoint(10,106));
        var now = Instant.parse("2026-12-13T02:00:00Z");
        var fix = new OrderTrackingRouteResponse.Origin(2,10.01,106,now);
        var start = new java.util.concurrent.CountDownLatch(1);
        var finish = new java.util.concurrent.CountDownLatch(1);
        var data = new VietmapRoutingClient.RouteData(new OrderTrackingRouteResponse.Geometry("LineString",
                List.of(List.of(106d,10.01),List.of(106d,10d))),1100,100000,fix,now);
        try(var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var leader=pool.submit(()->cache.resolve(quota,scope,now,fix,()->{
                start.countDown();
                try { assertTrue(finish.await(5,java.util.concurrent.TimeUnit.SECONDS)); }
                catch(InterruptedException ex) { throw new AssertionError(ex); }
                return data;
            }));
            assertTrue(start.await(3,java.util.concurrent.TimeUnit.SECONDS));
            var joining = new java.util.concurrent.atomic.AtomicReference<Thread>();
            var waiter=pool.submit(()->{
                joining.set(Thread.currentThread());
                return cache.resolve(quota,scope,now,fix,()->fail("duplicate request"));
            });
            try {
                org.awaitility.Awaitility.await().atMost(2,java.util.concurrent.TimeUnit.SECONDS)
                    .until(()->joining.get()!=null && joining.get().getState()==Thread.State.WAITING);
            } finally {
                finish.countDown();
            }
            assertSame(data,leader.get());
            assertSame(data,waiter.get());
            assertEquals(1,cache.stats().calls());
        }
        assertThrows(IllegalStateException.class,()->cache.resolve(quota,scope,now.plusSeconds(30),fix,
                ()->{throw new IllegalStateException("simulated");}));
        assertEquals(1,cache.stats().errors());
        assertSame(data,cache.resolve(quota,scope,now.plusSeconds(46),fix,()->data));
        assertEquals(3,cache.stats().calls());
    }

    @Test void compareSameRequestsBeforeAndAfterReuse() {
        var cache = new RouteReuse();
        var original = new TrackingRouteQuota(new TestRouteBudget());
        var updated = new TrackingRouteQuota(new TestRouteBudget());
        var scope = new TrackingRouteQuota.Scope(1,2,3,"car",new RoutePoint(10,106));
        var start = Instant.parse("2026-12-13T02:00:00Z");
        var before = new AtomicInteger();
        var after = new AtomicInteger();
        for(int sec: new int[]{0,16,32,48}) {
            var at=start.plusSeconds(sec);
            var fix=new OrderTrackingRouteResponse.Origin(sec,10.02,106,at);
            var data=new VietmapRoutingClient.RouteData(new OrderTrackingRouteResponse.Geometry("LineString",
                    List.of(List.of(106d,10.02),List.of(106d,10d))),2200,300000,fix,at);
            original.execute(scope,at,()->{before.incrementAndGet();return data;});
            cache.resolve(updated,scope,at,fix,()->{after.incrementAndGet();return data;});
        }
        assertEquals(4,before.get());
        assertEquals(2,after.get());
        assertEquals(2,cache.stats().hits());
    }

    @Test void twoClientsReuseOnlyFreshNearbySameScope() {
        var cache = new RouteReuse();
        var quota = new TrackingRouteQuota(new TestRouteBudget());
        var scope = new TrackingRouteQuota.Scope(1,2,3,"car",new RoutePoint(10,106));
        var start = Instant.parse("2026-12-13T02:00:00Z");
        var count = new AtomicInteger();
        for (int sec : new int[]{0, 1, 16, 31, 47}) {
            var time = start.plusSeconds(sec);
            var fix = new OrderTrackingRouteResponse.Origin(sec,sec==47?10.01:10.02,106,time);
            var result = cache.resolve(quota,scope,time,fix,()->{
                count.incrementAndGet();
                return new VietmapRoutingClient.RouteData(new OrderTrackingRouteResponse.Geometry("LineString",List.of()),100,200,fix,time);
            });
            assertEquals(sec < 30 ? start : time, result.generatedAt());
        }
        assertEquals(3,count.get());
        assertEquals(2,cache.stats().hits());
        var other = new TrackingRouteQuota.Scope(1,9,3,"car",scope.destination());
        assertThrows(TrackingRouteException.class,()->cache.resolve(quota,other,start.plusSeconds(48),
            new OrderTrackingRouteResponse.Origin(48,10.01,106,start.plusSeconds(48)),()->fail("must respect cooldown")));
    }
}
