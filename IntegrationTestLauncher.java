package com.ratelimiter;

import com.ratelimiter.client.ClientSimulator;
import com.ratelimiter.config.AppConfig;
import com.ratelimiter.util.Log;

/** Java-only integration launcher. Start the four servers first, then run this class. */
public final class IntegrationTestLauncher {
    private IntegrationTestLauncher() { }
    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.defaults();
        Log.info("TEST", "TEST 1 normal traffic: 5 requests through gateway 8080");
        ClientSimulator.run(config, new String[]{"--requests=5", "--interval=250", "--client=integration-normal"});
        Log.info("TEST", "TEST 2 rate-limit enforcement: 15 rapid requests");
        ClientSimulator.run(config, new String[]{"--requests=15", "--interval=0", "--client=integration-limit"});
        Log.info("TEST", "TEST 3 distributed traffic: same client key through gateway 1");
        ClientSimulator.run(config, new String[]{"--gateway=8080", "--requests=4", "--interval=0", "--client=integration-shared"});
        Log.info("TEST", "TEST 3 distributed traffic: same client key through gateway 2");
        ClientSimulator.run(config, new String[]{"--gateway=8082", "--requests=4", "--interval=0", "--client=integration-shared"});
        Log.info("TEST", "Integration scenarios dispatched. Inspect gateway and backend counters for observed results.");
    }
}