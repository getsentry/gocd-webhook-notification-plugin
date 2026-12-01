package net.getsentry.gocd.webhooknotifier;

import com.thoughtworks.go.plugin.api.GoApplicationAccessor;
import com.thoughtworks.go.plugin.api.request.GoApiRequest;
import com.thoughtworks.go.plugin.api.response.DefaultGoApiResponse;
import org.junit.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContaining;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class PluginRequestTest {
    @Test
    public void webhooksOverrideReplacesStoredSettings() throws Exception {
        GoApplicationAccessor accessor = mock(GoApplicationAccessor.class);

        PluginSettings settings = new PluginRequest(
                accessor, "https://api.example.com,audience1\nhttps://api-2.example.com\n")
                .getPluginSettings();

        assertThat(settings.getWebhooks(null), arrayContaining(
                new URLWithAuth("https://api.example.com", "audience1"),
                new URLWithAuth("https://api-2.example.com")));
        verifyNoInteractions(accessor);
    }

    @Test
    public void blankOverrideUsesStoredSettings() throws Exception {
        GoApplicationAccessor accessor = mock(GoApplicationAccessor.class);
        when(accessor.submit(any(GoApiRequest.class))).thenReturn(
                DefaultGoApiResponse.success("{\"webhooks\": \"https://stored.example.com\"}"));

        for (String override : new String[] {null, " \n"}) {
            PluginSettings settings = new PluginRequest(accessor, override).getPluginSettings();

            assertThat(settings.getWebhooks(null), arrayContaining(
                    new URLWithAuth("https://stored.example.com")));
        }
    }
}
