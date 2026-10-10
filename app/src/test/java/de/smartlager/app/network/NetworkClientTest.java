package de.smartlager.app.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class NetworkClientTest {
    private MockWebServer server;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
    }

    @After
    public void tearDown() throws IOException {
        server.shutdown();
    }

    @Test
    public void fetchExternalSendsAppUserAgentAndReadsResponse() throws Exception {
        server.enqueue(new MockResponse().setBody("product payload"));
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<String> responseBody = new AtomicReference<>();
        AtomicReference<IOException> failure = new AtomicReference<>();

        NetworkClient.getInstance().fetchExternal(server.url("/product").toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException exception) {
                failure.set(exception);
                completed.countDown();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try (response) {
                    responseBody.set(response.body().string());
                }
                completed.countDown();
            }
        });

        assertTrue("HTTP request did not complete", completed.await(5, TimeUnit.SECONDS));
        assertNull(failure.get());
        assertEquals("product payload", responseBody.get());

        RecordedRequest request = server.takeRequest(1, TimeUnit.SECONDS);
        assertEquals("/product", request.getPath());
        assertEquals("Lager-Terminal/1.0 (Android)", request.getHeader("User-Agent"));
    }
}