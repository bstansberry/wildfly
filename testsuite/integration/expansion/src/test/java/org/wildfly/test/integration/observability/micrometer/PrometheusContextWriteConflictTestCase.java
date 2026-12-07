/*
 * Copyright The WildFly Authors
 * SPDX-License-Identifier: Apache-2.0
 */
package org.wildfly.test.integration.observability.micrometer;

import static org.jboss.as.controller.descriptions.ModelDescriptionConstants.FAILURE_DESCRIPTION;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.wildfly.test.integration.observability.setuptask.PrometheusSetupTask.PROMETHEUS_REGISTRY_ADDRESS;

import org.arquillian.testcontainers.api.TestcontainersRequired;
import org.jboss.arquillian.container.test.api.Deployment;
import org.jboss.arquillian.container.test.api.RunAsClient;
import org.jboss.arquillian.junit5.ArquillianExtension;
import org.jboss.as.arquillian.api.ContainerResource;
import org.jboss.as.arquillian.api.ServerSetup;
import org.jboss.as.arquillian.container.ManagementClient;
import org.jboss.as.controller.client.helpers.Operations;
import org.jboss.as.test.shared.util.AssumeTestGroupUtil;
import org.jboss.dmr.ModelNode;
import org.jboss.shrinkwrap.api.Archive;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.WebArchive;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.wildfly.test.integration.observability.setuptask.PrometheusSetupTask;
import org.wildfly.test.stabilitylevel.StabilityServerSetupSnapshotRestoreTasks;

/**
 * Checks that Micrometer cannot claim the Metrics subsystem's Prometheus endpoint.
 */
@ExtendWith(ArquillianExtension.class)
@ServerSetup({StabilityServerSetupSnapshotRestoreTasks.Community.class, PrometheusSetupTask.class})
@TestcontainersRequired
@RunAsClient
public class PrometheusContextWriteConflictTestCase {
    @ContainerResource
    private ManagementClient managementClient;

    /**
     * Provides an Arquillian deployment so the management test runs against the configured server.
     */
    @Deployment
    public static Archive<?> deploy() {
        return ShrinkWrap.create(WebArchive.class, "micrometer-context-write-conflict.war");
    }

    /**
     * Runs only with a server configuration that includes the Metrics endpoint and Micrometer registry.
     */
    @BeforeAll
    public static void beforeClass() {
        assumeFalse(AssumeTestGroupUtil.isBootableJar() || AssumeTestGroupUtil.isWildFlyPreview()
                || System.getProperty("ts.layers") != null || System.getProperty("ts.galleon") != null,
                "Not supported in this configuration");
    }

    /**
     * Verifies that Metrics prevents Micrometer from writing the conflicting context.
     */
    @Test
    public void rejectMetricsContextWrite() throws Exception {
        ModelNode writeResponse = managementClient.getControllerClient().execute(
                Operations.createWriteAttributeOperation(PROMETHEUS_REGISTRY_ADDRESS, "context", "/metrics"));
        assertFalse(Operations.isSuccessfulOutcome(writeResponse), writeResponse.asString());
        assertTrue(writeResponse.get(FAILURE_DESCRIPTION).asString().contains("WFLYMMTREXT0017"),
                writeResponse.asString());
    }
}
