package com.provena.runtime.temporal;

import com.provena.platform.secret.SecretBox;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.client.schedules.ScheduleClient;
import io.temporal.client.schedules.ScheduleClientOptions;
import io.temporal.common.converter.CodecDataConverter;
import io.temporal.common.converter.DataConverter;
import io.temporal.common.converter.DefaultDataConverter;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Connects to Temporal and starts the workers of this process. */
@Configuration
@EnableConfigurationProperties(TemporalSettings.class)
public class TemporalConfig {

  @Bean(destroyMethod = "shutdown")
  WorkflowServiceStubs temporalServer(TemporalSettings settings) {
    return WorkflowServiceStubs.newServiceStubs(
        WorkflowServiceStubsOptions.newBuilder().setTarget(settings.address()).build());
  }

  public static DataConverter dataConverter(SecretBox secretBox) {
    DataConverter json =
        DefaultDataConverter.newDefaultInstance()
            .withPayloadConverterOverrides(new JsonConverter());
    return new CodecDataConverter(json, List.of(new LockedPayloads(secretBox)));
  }

  @Bean
  WorkflowClient temporalClient(
      WorkflowServiceStubs server, TemporalSettings settings, SecretBox secretBox) {
    return WorkflowClient.newInstance(
        server,
        WorkflowClientOptions.newBuilder()
            .setNamespace(settings.namespace())
            .setDataConverter(dataConverter(secretBox))
            .build());
  }

  @Bean
  ScheduleClient scheduleClient(
      WorkflowServiceStubs server, TemporalSettings settings, SecretBox secretBox) {
    return ScheduleClient.newInstance(
        server,
        ScheduleClientOptions.newBuilder()
            .setNamespace(settings.namespace())
            .setDataConverter(dataConverter(secretBox))
            .build());
  }
}
