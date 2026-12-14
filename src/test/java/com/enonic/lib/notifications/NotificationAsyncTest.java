package com.enonic.lib.notifications;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import com.enonic.xp.context.ContextAccessor;
import com.enonic.xp.context.ContextBuilder;
import com.enonic.xp.testing.ScriptTestSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * sendAsync callbacks are invoked from a background thread. On GraalJS a script context admits one
 * thread at a time, so a callback can only run once the calling script has released its context:
 * the script starts the send and returns, and the test waits for the callback here, in Java.
 * Runs on every configured script engine (test, testGraalJS).
 */
public class NotificationAsyncTest
    extends ScriptTestSupport
{
    private static final String SCRIPT = "/test/notifications-async-test.js";

    private HttpServer pushService;

    private volatile int responseStatus = 201;

    @BeforeEach
    void startPushService()
        throws Exception
    {
        pushService = HttpServer.create( new InetSocketAddress( "127.0.0.1", 0 ), 0 );
        pushService.createContext( "/push", exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders( responseStatus, -1 );
            exchange.close();
        } );
        pushService.start();
    }

    @AfterEach
    void stopPushService()
    {
        pushService.stop( 0 );
    }

    private String endpoint()
    {
        return "http://127.0.0.1:" + pushService.getAddress().getPort() + "/push";
    }

    private Recorder sendAsyncAsCaller( final String function, final String endpoint )
    {
        final Recorder recorder = new Recorder();
        ContextBuilder.from( ContextAccessor.current() )
            .attribute( "caller", "the-caller" )
            .build()
            .runWith( () -> runFunction( SCRIPT, function, endpoint, recorder ) );
        return recorder;
    }

    @Test
    void successCallbackRunsInCallerContext()
        throws Exception
    {
        final Recorder recorder = sendAsyncAsCaller( "sendAsync", endpoint() );

        recorder.awaitCalls( 1 );
        assertEquals( List.of( "success:201" ), recorder.calls );
        assertEquals( "the-caller", recorder.callerAttribute );
    }

    @Test
    void errorCallbackOnRejectedPush()
        throws Exception
    {
        responseStatus = 410;

        final Recorder recorder = sendAsyncAsCaller( "sendAsync", endpoint() );

        recorder.awaitCalls( 1 );
        assertEquals( List.of( "error:410" ), recorder.calls );
        assertEquals( "the-caller", recorder.callerAttribute );
    }

    @Test
    void errorCallbackWithZeroOnConnectFailure()
        throws Exception
    {
        final Recorder recorder = sendAsyncAsCaller( "sendAsync", "http://--" );

        recorder.awaitCalls( 1 );
        assertEquals( List.of( "error:0" ), recorder.calls );
    }

    @Test
    void failingSuccessCallbackIsNotReportedAsError()
        throws Exception
    {
        final Recorder recorder = sendAsyncAsCaller( "sendAsyncFailingSuccessCallback", endpoint() );

        recorder.awaitCalls( 1 );
        // the send worker has finished: a wrongly triggered error callback would have been recorded
        recorder.awaitWorker();
        assertEquals( List.of( "success:201" ), recorder.calls );
    }

    public static final class Recorder
    {
        final List<String> calls = new CopyOnWriteArrayList<>();

        private final CountDownLatch called = new CountDownLatch( 1 );

        volatile Object callerAttribute;

        private volatile Thread worker;

        public void record( final String outcome, final Number status )
        {
            worker = Thread.currentThread();
            callerAttribute = ContextAccessor.current().getAttribute( "caller" );
            calls.add( outcome + ":" + status.intValue() );
            called.countDown();
        }

        void awaitCalls( final int count )
            throws InterruptedException
        {
            assertTrue( called.await( 30, TimeUnit.SECONDS ), "callback was not invoked" );
            assertTrue( calls.size() >= count );
        }

        void awaitWorker()
            throws InterruptedException
        {
            assertTrue( worker.join( Duration.ofSeconds( 30 ) ), "send worker did not finish" );
        }
    }
}
