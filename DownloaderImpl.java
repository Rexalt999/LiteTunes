package app.litetunes;

import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

/** Minimal OkHttp bridge that NewPipeExtractor uses for every network request. */
final class DownloaderImpl extends Downloader {
    static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0";

    private final OkHttpClient client = new OkHttpClient.Builder()
            .readTimeout(30, TimeUnit.SECONDS)
            .connectTimeout(15, TimeUnit.SECONDS)
            .build();

    @Override
    public Response execute(Request request) throws IOException, ReCaptchaException {
        byte[] data = request.dataToSend();
        RequestBody body = data != null ? RequestBody.create(null, data) : null;

        okhttp3.Request.Builder builder = new okhttp3.Request.Builder()
                .method(request.httpMethod(), body)
                .url(request.url())
                .addHeader("User-Agent", USER_AGENT);

        for (Map.Entry<String, List<String>> e : request.headers().entrySet()) {
            builder.removeHeader(e.getKey());
            for (String value : e.getValue()) {
                builder.addHeader(e.getKey(), value);
            }
        }

        try (okhttp3.Response response = client.newCall(builder.build()).execute()) {
            if (response.code() == 429) {
                throw new ReCaptchaException("reCaptcha challenge requested", request.url());
            }
            ResponseBody responseBody = response.body();
            String text = responseBody != null ? responseBody.string() : null;
            return new Response(
                    response.code(),
                    response.message(),
                    response.headers().toMultimap(),
                    text,
                    response.request().url().toString());
        }
    }
}
