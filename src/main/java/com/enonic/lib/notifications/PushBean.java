package com.enonic.lib.notifications;

import java.io.IOException;
import java.net.URI;
import java.security.GeneralSecurityException;
import java.security.Security;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.jose4j.lang.JoseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Utils;

import com.enonic.xp.context.Context;
import com.enonic.xp.context.ContextAccessor;
import com.enonic.xp.context.ContextBuilder;

public final class PushBean
{
    private static final Logger LOG = LoggerFactory.getLogger( PushBean.class );

    static
    {
        if ( Security.getProvider( BouncyCastleProvider.PROVIDER_NAME ) == null )
        {
            Security.addProvider( new BouncyCastleProvider() );
        }
    }

    private String endpoint;

    private String publicKey;

    private String privateKey;

    private String auth;

    private String receiverKey;

    private String payload;

    private String subject;

    private Consumer<Integer> success;

    private Consumer<Integer> error;

    public int send()
        throws InterruptedException, GeneralSecurityException, JoseException, ExecutionException, IOException
    {
        return doSend();
    }

    /**
     * Sends in the background and reports the outcome to the success or error callback.
     * <p>
     * The callbacks run in the caller's XP context (user, repository, branch), like lib-cron jobs, so
     * they can act on the outcome — e.g. remove an expired subscription on 404/410. On GraalJS a
     * script context admits one thread at a time: XP makes a callback wait until the context is
     * idle, so callbacks run after the calling script has finished and must not be awaited from it.
     * On Nashorn a callback can run at any time, even before the calling script continues.
     */
    public void sendAsync()
    {
        // a snapshot: the caller's identity, repository and branch, without sharing its mutable local scope
        final Context callerContext = ContextBuilder.copyOf( ContextAccessor.current() ).build();
        Thread.startVirtualThread( () -> callerContext.runWith( this::doSendAsync ) );
    }

    private int doSend()
        throws InterruptedException, GeneralSecurityException, JoseException, ExecutionException, IOException
    {
        final Notification notification = new Notification( endpoint, receiverKey, auth, payload );

        final PushService pushService = new PushService();
        pushService.setPublicKey( Utils.loadPublicKey( publicKey ) );
        pushService.setPrivateKey( Utils.loadPrivateKey( privateKey ) );

        if ( subject != null && !subject.isBlank() )
        {
            pushService.setSubject( subject );
        }

        final HttpResponse httpResponse = pushService.send( notification, Encoding.AES128GCM );
        final int status = httpResponse.getStatusLine().getStatusCode();
        if ( ( status < 200 || status >= 300 ) && LOG.isDebugEnabled() )
        {
            LOG.debug( "Web push rejected: status={} host={} body={}", status, endpointHost(), readBody( httpResponse ) );
        }
        return status;
    }

    private static String readBody( final HttpResponse httpResponse )
    {
        try
        {
            return httpResponse.getEntity() != null ? EntityUtils.toString( httpResponse.getEntity() ) : "";
        }
        catch ( final IOException e )
        {
            return "<unreadable: " + e.getMessage() + ">";
        }
    }

    private void doSendAsync()
    {
        int status;
        try
        {
            status = doSend();
        }
        catch ( final Throwable t )
        {
            // the exception message can repeat the endpoint URL, which carries the subscription token
            LOG.debug( "Web push failed: host={} error={}", endpointHost(), t.getClass().getName() );
            status = 0;
        }

        final Consumer<Integer> callback = status >= 200 && status < 300 ? success : error;
        if ( callback != null )
        {
            try
            {
                callback.accept( status );
            }
            catch ( final RuntimeException e )
            {
                // a failing success callback must not be reported to the error callback as a failed send
                LOG.warn( "Push notification callback failed: host={}", endpointHost(), e );
            }
        }
    }

    /**
     * The push service host, for logs: the endpoint URL itself identifies the subscription and must not be logged.
     */
    private String endpointHost()
    {
        try
        {
            return URI.create( endpoint ).getHost();
        }
        catch ( final RuntimeException e )
        {
            return null;
        }
    }

    public void setEndpoint( final String endpoint )
    {
        this.endpoint = endpoint;
    }

    public void setPublicKey( final String publicKey )
    {
        this.publicKey = publicKey;
    }

    public void setPrivateKey( final String privateKey )
    {
        this.privateKey = privateKey;
    }

    public void setAuth( final String auth )
    {
        this.auth = auth;
    }

    public void setPayload( final String payload )
    {
        this.payload = payload;
    }

    public void setSubject( final String subject )
    {
        this.subject = subject;
    }

    public void setReceiverKey( final String receiverKey )
    {
        this.receiverKey = receiverKey;
    }

    public void setSuccess( final Consumer<Integer> success )
    {
        this.success = success;
    }

    public void setError( final Consumer<Integer> error )
    {
        this.error = error;
    }
}
