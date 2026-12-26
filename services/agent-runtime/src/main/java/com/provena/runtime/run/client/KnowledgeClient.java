package com.provena.runtime.run.client;

import com.provena.contract.knowledge.JudgeAnswer;
import com.provena.contract.knowledge.JudgeQuestion;
import com.provena.contract.knowledge.MessageAnswer;
import com.provena.contract.knowledge.MessageQuestion;
import com.provena.contract.knowledge.ScoreAnswer;
import com.provena.contract.knowledge.ScoreQuestion;
import com.provena.contract.knowledge.SearchAnswer;
import com.provena.contract.knowledge.SearchQuestion;
import com.provena.platform.http.InternalClient;
import com.provena.platform.http.InternalHttp;
import com.provena.platform.security.Caller;
import com.provena.runtime.run.model.AppAnswer;
import com.provena.runtime.run.model.AppQuestion;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Searches the company's knowledge, with the rights of the person who asks. */
@Component
public class KnowledgeClient {

  private final InternalClient knowledge;

  public KnowledgeClient(InternalHttp http, @Value("${provena.knowledge-url}") String address) {
    this.knowledge = http.to("knowledge", address, Duration.ofSeconds(60));
  }

  public SearchAnswer search(Caller caller, SearchQuestion question) {
    return knowledge.post(caller, "/internal/search", question, SearchAnswer.class);
  }

  public ScoreAnswer score(Caller caller, ScoreQuestion question) {
    return knowledge.post(caller, "/internal/score", question, ScoreAnswer.class);
  }

  public MessageAnswer nextMessage(Caller caller, MessageQuestion question) {
    return knowledge.post(caller, "/internal/next-message", question, MessageAnswer.class);
  }

  public AppAnswer playApp(Caller caller, AppQuestion question) {
    return knowledge.post(caller, "/internal/app-answer", question, AppAnswer.class);
  }

  public JudgeAnswer judge(Caller caller, JudgeQuestion question) {
    return knowledge.post(caller, "/internal/judge", question, JudgeAnswer.class);
  }
}
