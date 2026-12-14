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

package net.getsentry.gocd.webhooknotifier.requests;

import org.junit.Test;
import org.skyscreamer.jsonassert.JSONAssert;

public class AgentStatusRequestTest {

    // The body GoCD sends for an agent-status notification (API 4.0): the
    // agent's fields sit at the top level.
    private static final String GOCD_BODY = "{\n" +
            "  \"uuid\": \"uuid\",\n" +
            "  \"host_name\": \"hostname\",\n" +
            "  \"is_elastic\": true,\n" +
            "  \"ip_address\": \"1.1.1.1\",\n" +
            "  \"operating_system\": \"windows 2008\",\n" +
            "  \"free_space\": \"100 bytes\",\n" +
            "  \"agent_config_state\": \"enabled\",\n" +
            "  \"agent_state\": \"idle\",\n" +
            "  \"build_state\": \"idle\",\n" +
            "  \"transition_time\": \"2016-04-06T12:50:03.317+0000\"\n" +
            "}";

    @Test
    public void shouldDeserializeFromJSONWithoutLoosingAnyData() throws Exception {
        AgentStatusRequest request = AgentStatusRequest.fromJSON(GOCD_BODY);
        String serializedAgain = AgentStatusRequest.GSON.toJson(request);
        JSONAssert.assertEquals(GOCD_BODY, serializedAgain, true);
    }
}
