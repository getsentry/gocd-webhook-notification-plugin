/*
 * Copyright 2018 ThoughtWorks, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package net.getsentry.gocd.webhooknotifier;

import com.thoughtworks.go.plugin.api.GoApplicationAccessor;
import com.thoughtworks.go.plugin.api.request.DefaultGoApiRequest;
import com.thoughtworks.go.plugin.api.response.GoApiResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static net.getsentry.gocd.webhooknotifier.Constants.PLUGIN_IDENTIFIER;
import static net.getsentry.gocd.webhooknotifier.Constants.PLUGIN_SETTINGS_PROCESSOR_API_VERSION;


/**
 * Instances of this class know how to send messages to the GoCD Server.
 */
public class PluginRequest {
    /**
     * Names a file whose contents replace the webhooks configured in GoCD's
     * plugin settings, so the list can be deployed with the server rather
     * than edited by hand in the admin UI. If the file is missing, unreadable,
     * or blank, the plugin settings are used as before.
     */
    public static final String WEBHOOKS_FILE_ENV_VAR = "GOCD_WEBHOOK_NOTIFIER_WEBHOOKS_FILE";

    private final GoApplicationAccessor accessor;
    private final String webhooksFile;

    public PluginRequest(GoApplicationAccessor accessor) {
        this(accessor, System.getenv(WEBHOOKS_FILE_ENV_VAR));
    }

    PluginRequest(GoApplicationAccessor accessor, String webhooksFile) {
        this.accessor = accessor;
        this.webhooksFile = webhooksFile;
    }

    public PluginSettings getPluginSettings() throws ServerRequestFailedException {
        if (webhooksFile != null && !webhooksFile.isEmpty()) {
            // Read on every call: a mounted ConfigMap can change underneath us.
            try {
                String webhooks = new String(Files.readAllBytes(Paths.get(webhooksFile)), StandardCharsets.UTF_8);
                if (!webhooks.trim().isEmpty()) {
                    return PluginSettings.fromWebhooks(webhooks);
                }
                System.out.println(WEBHOOKS_FILE_ENV_VAR + "=" + webhooksFile + " is blank; using plugin settings");
            } catch (IOException e) {
                System.out.println("Could not read " + WEBHOOKS_FILE_ENV_VAR + "=" + webhooksFile
                    + "; using plugin settings: " + e);
            }
        }
        DefaultGoApiRequest request = new DefaultGoApiRequest(
            Constants.REQUEST_SERVER_GET_PLUGIN_SETTINGS,
            PLUGIN_SETTINGS_PROCESSOR_API_VERSION,
            PLUGIN_IDENTIFIER);
        GoApiResponse response = accessor.submit(request);

        if (response.responseCode() != 200) {
            throw ServerRequestFailedException.getPluginSettings(response);
        }

        return PluginSettings.fromJSON(response.responseBody());
    }

}
