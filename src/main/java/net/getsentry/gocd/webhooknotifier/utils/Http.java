package net.getsentry.gocd.webhooknotifier.utils;

import org.apache.http.Header;
import org.apache.http.HttpHeaders;
import org.apache.http.HttpResponse;
import org.apache.http.client.HttpClient;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.message.BasicHeader;
import org.apache.http.util.EntityUtils;

import net.getsentry.gocd.webhooknotifier.PluginRequest;
import net.getsentry.gocd.webhooknotifier.PluginSettings;
import net.getsentry.gocd.webhooknotifier.ServerRequestFailedException;
import net.getsentry.gocd.webhooknotifier.URLWithAuth;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import com.google.gson.FieldNamingPolicy;
import com.google.common.util.concurrent.ThreadFactoryBuilder;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URL;
import io.sentry.Sentry;
import io.sentry.ISpan;

public class Http {
  private static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSSZ";
  protected static final String SIGNATURE_HEADER = "x-gocd-signature";
  protected static final String GCP_AUTH_METADATA_URL = "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/identity?audience=";

  private static final Gson GSON = new GsonBuilder()
      .registerTypeAdapter(Date.class, new DefaultDateTypeAdapter(DATE_PATTERN))
      .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
      .create();

  // A request without timeouts can block every later notification to the same
  // receiver until the kernel gives up on the connection (~127s for an
  // unanswered SYN). Bound every phase.
  static final RequestConfig REQUEST_CONFIG = RequestConfig.custom()
      .setConnectTimeout(5_000)
      .setSocketTimeout(10_000)
      .setConnectionRequestTimeout(5_000)
      .build();

  // Shared across notifications so connections to each receiver are pooled and reused.
  private static final HttpClient CLIENT = HttpClientBuilder.create().build();

  // GoCD delivers notifications on a single thread and drops any that wait too long, so each receiver
  // gets its own queue: a slow one can't delay the others. One thread per queue keeps events in order.
  private static final int MAX_QUEUED_PER_RECEIVER = 10_000;
  private static final ConcurrentHashMap<String, ExecutorService> RECEIVER_QUEUES = new ConcurrentHashMap<>();

  private static ExecutorService receiverQueue(URL url) {
    return RECEIVER_QUEUES.computeIfAbsent(url.toString(), key -> new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(MAX_QUEUED_PER_RECEIVER),
        new ThreadFactoryBuilder().setDaemon(true).setNameFormat("webhook-" + url.getHost() + "-%d").build()));
  }

  public static void pingWebhooks(PluginRequest pluginRequest, String type, Object originalPayload, HttpClient client)
      throws ServerRequestFailedException {
    HashMap<String, Object> responseJson = new HashMap<>();
    responseJson.put("type", type);
    responseJson.put("data", originalPayload);

    String responseJsonStr = GSON.toJson(responseJson);

    PluginSettings ps = pluginRequest.getPluginSettings();
    if (ps == null) {
      // This can occur when the plugin is first installed
      return;
    }

    for (URLWithAuth urlWithAuth : ps.getWebhooks()) {
      URL url = urlWithAuth.getUrl();
      if (url == null) {
        continue;
      }
      try {
        receiverQueue(url).execute(() -> pingWebhook(urlWithAuth, type, responseJsonStr, client));
      } catch (RejectedExecutionException e) {
        System.out.printf("Dropped webhook to %s: %d already queued\n", url, MAX_QUEUED_PER_RECEIVER);
        Sentry.captureException(e);
      }
    }
  }

  private static void pingWebhook(URLWithAuth urlWithAuth, String type, String body, HttpClient client) {
    URL url = urlWithAuth.getUrl();
    ISpan webhookSpan = Sentry.startTransaction("webhook.notification", type);
    ISpan httpPostSpan = null;
    try {
      List<Header> headers = new ArrayList<Header>();
      String authToken = Auth.getAuthToken(urlWithAuth, client);
      if (authToken != null) {
        headers.add(new BasicHeader(HttpHeaders.AUTHORIZATION, "Bearer " + authToken));
      }
      if (urlWithAuth.getSecretValue() != null) {
        headers.add(new BasicHeader("x-gocd-signature", Auth.createSignature(body, urlWithAuth.getSecretValue())));
      }

      httpPostSpan = webhookSpan.startChild("http.post");
      httpPostSpan.setData("webhook.url", url.toString());
      System.out.printf("Sending webhook to %s\n", url.toString());
      HttpResponse response = post(url, body, client, headers.toArray(new Header[0]));
      int statusCode = response.getStatusLine().getStatusCode();
      // Release the connection back to the pool.
      EntityUtils.consumeQuietly(response.getEntity());
      httpPostSpan.setData("webhook.status_code", statusCode);
    } catch (Exception e) {
      System.out.printf("    😺 failed to post request to %s with audience %s: %s\n", url, urlWithAuth.getAudience(), e.getMessage());
      Sentry.captureException(e);
    } finally {
      if (httpPostSpan != null) {
        httpPostSpan.finish();
      }
      webhookSpan.finish();
    }
  }

  public static void pingWebhooks(PluginRequest pluginRequest, String type, Object originalPayload)
      throws ServerRequestFailedException {
    pingWebhooks(pluginRequest, type, originalPayload, CLIENT);
  }

  protected static HttpResponse post(URL endpoint, String requestBody, HttpClient client, Header... headers)
      throws UnsupportedEncodingException, IOException {
    HttpPost post = new HttpPost(endpoint.toString());
    post.setConfig(REQUEST_CONFIG);
    post.setEntity(new StringEntity(requestBody));
    post.setHeader("Content-type", "application/json");
    for (Header header : headers) {
      post.setHeader(header);
    }
    return client.execute(post);
  }
}
