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

import static net.getsentry.gocd.webhooknotifier.Constants.PLUGIN_IDENTIFIER;
import static net.getsentry.gocd.webhooknotifier.Constants.PLUGIN_SETTINGS_PROCESSOR_API_VERSION;


/**
 * Instances of this class know how to send messages to the GoCD Server.
 */
public class PluginRequest {
    /**
     * When set, its value replaces the webhooks configured in GoCD's plugin
     * settings, so the list can be deployed with the server rather than
     * edited by hand in the admin UI.
     */
    public static final String WEBHOOKS_ENV_VAR = "GOCD_WEBHOOK_NOTIFIER_WEBHOOKS";

    private final GoApplicationAccessor accessor;
    private final String webhooksOverride;

    public PluginRequest(GoApplicationAccessor accessor) {
        this(accessor, System.getenv(WEBHOOKS_ENV_VAR));
    }

    PluginRequest(GoApplicationAccessor accessor, String webhooksOverride) {
        this.accessor = accessor;
        this.webhooksOverride = webhooksOverride;
    }

    public PluginSettings getPluginSettings() throws ServerRequestFailedException {
        if (webhooksOverride != null && !webhooksOverride.trim().isEmpty()) {
            return PluginSettings.fromWebhooks(webhooksOverride);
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
