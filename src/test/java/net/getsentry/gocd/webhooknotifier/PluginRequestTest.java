package net.getsentry.gocd.webhooknotifier;

import com.thoughtworks.go.plugin.api.GoApplicationAccessor;
import com.thoughtworks.go.plugin.api.request.GoApiRequest;
import com.thoughtworks.go.plugin.api.response.DefaultGoApiResponse;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContaining;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class PluginRequestTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void webhooksFileReplacesStoredSettings() throws Exception {
        GoApplicationAccessor accessor = mock(GoApplicationAccessor.class);
        File file = tmp.newFile("webhooks");
        Files.write(file.toPath(),
                "https://api.example.com,audience1\nhttps://api-2.example.com\n".getBytes(StandardCharsets.UTF_8));

        PluginSettings settings = new PluginRequest(accessor, file.getPath()).getPluginSettings();

        assertThat(settings.getWebhooks(null), arrayContaining(
                new URLWithAuth("https://api.example.com", "audience1"),
                new URLWithAuth("https://api-2.example.com")));
        verifyNoInteractions(accessor);
    }

    @Test(expected = UncheckedIOException.class)
    public void unreadableWebhooksFileFailsInsteadOfFallingBack() throws Exception {
        GoApplicationAccessor accessor = mock(GoApplicationAccessor.class);

        new PluginRequest(accessor, new File(tmp.getRoot(), "missing").getPath()).getPluginSettings();
    }

    @Test
    public void withoutAWebhooksFileItUsesStoredSettings() throws Exception {
        GoApplicationAccessor accessor = mock(GoApplicationAccessor.class);
        when(accessor.submit(any(GoApiRequest.class))).thenReturn(
                DefaultGoApiResponse.success("{\"webhooks\": \"https://stored.example.com\"}"));

        for (String webhooksFile : new String[] {null, ""}) {
            PluginSettings settings = new PluginRequest(accessor, webhooksFile).getPluginSettings();

            assertThat(settings.getWebhooks(null), arrayContaining(
                    new URLWithAuth("https://stored.example.com")));
        }
    }
}
