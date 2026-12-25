package com.provena.studio.testing.client;

import com.provena.contract.knowledge.SampleQuestion;
import com.provena.contract.knowledge.SearchAnswer;
import com.provena.contract.knowledge.SearchAnswer.Passage;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Reads some passages of the company's documents, with the rights of the person who asks. */
@Component
public class KnowledgeSamplesClient {

  private static final int PASSAGES = 8;

  private final InternalClient knowledge;

  public KnowledgeSamplesClient(
      InternalHttp http, @Value("${provena.knowledge-url}") String address) {
    this.knowledge = http.to("knowledge", address, Duration.ofSeconds(10));
  }

  public List<Passage> pick(Caller caller, String collection) {
    return knowledge
        .post(
            caller,
            "/internal/samples",
            new SampleQuestion(collection, PASSAGES),
            SearchAnswer.class)
        .passages();
  }
}
