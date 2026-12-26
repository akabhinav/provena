package com.provena.studio.release.service;

import com.provena.platform.security.Caller;
import com.provena.platform.signing.SignedText;
import com.provena.platform.signing.TextSigner;
import com.provena.release.model.ReleaseMessage;
import com.provena.release.service.ReceiveReleaseService;
import com.provena.spec.AgentBundle;
import com.provena.spec.SpecJson;
import com.provena.studio.release.client.RunSideClient;
import com.provena.studio.release.model.ReleaseTask;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Shows the run side an agent that may only be tested. Sending the same one again is harmless. */
@Service
public class SendTestReleaseService {

  private final RunSideClient runSideClient;
  private final TextSigner textSigner;

  public SendTestReleaseService(RunSideClient runSideClient, TextSigner textSigner) {
    this.runSideClient = runSideClient;
    this.textSigner = textSigner;
  }

  void send(UUID tenantId, AgentBundle bundle) {
    String purpose = ReceiveReleaseService.purposeFor(tenantId, ReleaseMessage.TEST);
    SignedText signed = textSigner.sign(purpose, SpecJson.write(bundle));
    ReleaseMessage message = new ReleaseMessage(signed, ReleaseMessage.TEST, null);
    for (ReleaseTask.Target target : ReleaseTask.Target.values()) {
      runSideClient.send(Caller.service(tenantId, "studio-api"), target, message);
    }
  }
}
