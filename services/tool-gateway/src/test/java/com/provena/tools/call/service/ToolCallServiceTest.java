package com.provena.tools.call.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.provena.contract.approval.ApprovalVerdict;
import com.provena.contract.approval.UseApproval;
import com.provena.contract.approval.UsedApproval;
import com.provena.contract.tool.RunContext;
import com.provena.contract.tool.ToolCallRequest;
import com.provena.contract.tool.ToolOutcome;
import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.tenant.TenantSession;
import com.provena.release.model.Deployment;
import com.provena.release.repository.ReleaseRepository;
import com.provena.spec.AgentBundle;
import com.provena.spec.AgentSpec;
import com.provena.spec.AgentType;
import com.provena.spec.Autonomy;
import com.provena.spec.Limits;
import com.provena.spec.ModelChoice;
import com.provena.spec.ModelTier;
import com.provena.spec.Money;
import com.provena.spec.RunMode;
import com.provena.spec.SpendLimit;
import com.provena.spec.ToolGrant;
import com.provena.spec.ToolRisk;
import com.provena.testing.TestDatabase;
import com.provena.tools.call.client.AppClient;
import com.provena.tools.call.client.AppLookup;
import com.provena.tools.call.client.AppResult;
import com.provena.tools.call.client.ApprovalClient;
import com.provena.tools.call.client.OutcomeUnknownException;
import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.call.repository.DailyTotalRepository;
import com.provena.tools.call.repository.ToolCallRepository;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.Connection.Login;
import com.provena.tools.connection.model.Tool;
import com.provena.tools.connection.repository.ConnectionRepository;
import com.provena.tools.connection.repository.ToolRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcTransactionManager;

/** Runs the whole flow against a real database and an app that fails on purpose. */
class ToolCallServiceTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID AGENT = UUID.randomUUID();
  private static final Caller CALLER = new Caller(TENANT, "user-1", "User", Set.of());
  private static final DataSource DATABASE =
      TestDatabase.create("toolcalls", "classpath:db/release", "classpath:db/migration");

  private final FakePayments app = new FakePayments();
  private final ApprovalClient approvals = mock(ApprovalClient.class);
  private final JdbcClient jdbc = JdbcClient.create(DATABASE);
  private final TenantSession session =
      new TenantSession(jdbc, new JdbcTransactionManager(DATABASE));
  private final ToolCallRepository toolCalls = new ToolCallRepository(jdbc);
  private ToolCallService service;

  @BeforeEach
  void setUp() {
    ConnectionRepository connections = new ConnectionRepository(jdbc);
    ToolRepository tools = new ToolRepository(jdbc);
    ReleaseRepository releases = new ReleaseRepository(jdbc);
    session.inTransaction(TENANT, () -> seed(connections, tools, releases));
    AppCallService appCalls =
        new AppCallService(List.of(app), connections, session, (tenant, connection) -> "");
    TrustedRecordService records = new TrustedRecordService(tools, session, appCalls);
    service =
        new ToolCallService(
            new PrepareCallService(session, tools, releases),
            new DecideCallService(records, approvals),
            new ClaimService(
                toolCalls, new DailyTotalRepository(jdbc), new AuditRepository(jdbc), session),
            appCalls);
  }

  @Test
  void theSameCallTwicePaysOnce() {
    ToolOutcome first = service.call(CALLER, pay("twice", 100));
    ToolOutcome second = service.call(CALLER, pay("twice", 100));

    assertThat(first.status()).isEqualTo(ToolOutcome.Status.FINISHED);
    assertThat(second.status()).isEqualTo(ToolOutcome.Status.FINISHED);
    assertThat(app.payments("twice")).isEqualTo(1);
  }

  @Test
  void fiftyWorkersWithTheSameCallPayOnce() throws Exception {
    try (ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor()) {
      for (int worker = 0; worker < 50; worker++) {
        workers.submit(() -> service.call(CALLER, pay("crowd", 100)));
      }
    }
    assertThat(app.payments("crowd")).isEqualTo(1);
  }

  @Test
  void aPaymentWithALostAnswerIsFoundAndNotRepeated() {
    app.loseNextAnswer = true;
    assertThatThrownBy(() -> service.call(CALLER, pay("lost", 100)))
        .isInstanceOf(OutcomeUnknownException.class);

    ToolOutcome retry = service.call(CALLER, pay("lost", 100));

    assertThat(retry.status()).isEqualTo(ToolOutcome.Status.FINISHED);
    assertThat(app.payments("lost")).isEqualTo(1);
  }

  @Test
  void aPaymentThatNeverArrivedIsSentAgainOnlyAfterItsTimeLimit() {
    app.dropNextRequest = true;
    assertThatThrownBy(() -> service.call(CALLER, pay("dropped", 100)))
        .isInstanceOf(OutcomeUnknownException.class);
    assertThatThrownBy(() -> service.call(CALLER, pay("dropped", 100)))
        .isInstanceOf(TryAgainLaterException.class);

    makeFirstTryOld("dropped");
    assertThat(service.call(CALLER, pay("dropped", 100)).status())
        .isEqualTo(ToolOutcome.Status.FINISHED);
    assertThat(app.payments("dropped")).isEqualTo(1);
  }

  @Test
  void anAppThatCannotTellSendsTheQuestionToAPerson() {
    app.loseNextAnswer = true;
    app.canLookUp = false;
    assertThatThrownBy(() -> service.call(CALLER, pay("unsure", 100)))
        .isInstanceOf(OutcomeUnknownException.class);
    makeFirstTryOld("unsure");

    assertThat(service.call(CALLER, pay("unsure", 100)).status())
        .isEqualTo(ToolOutcome.Status.NEEDS_CHECK);

    when(approvals.use(any(), any(), any()))
        .thenReturn(new UsedApproval(ApprovalVerdict.HAPPENED, "x"));
    ToolCallRequest checked = withApproval(pay("unsure", 100));
    assertThat(service.call(CALLER, checked).status()).isEqualTo(ToolOutcome.Status.FINISHED);
    assertThat(app.payments("unsure")).isEqualTo(1);
  }

  @Test
  void manySmallPaymentsAtOnceNeverPassTheDailyLimit() throws Exception {
    AtomicInteger paid = new AtomicInteger();
    UUID busyAgent = UUID.randomUUID();
    release(busyAgent);
    try (ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor()) {
      for (int number = 0; number < 40; number++) {
        String callId = "small-" + number;
        workers.submit(() -> {
          ToolOutcome outcome = service.call(CALLER, pay(callId, 400, busyAgent));
          if (outcome.status() == ToolOutcome.Status.FINISHED) {
            paid.incrementAndGet();
          }
        });
      }
    }
    assertThat(paid.get()).isEqualTo(5);
  }

  @Test
  void anApprovalForAnotherActionIsRefused() {
    when(approvals.use(any(), any(), any())).thenReturn(new UsedApproval(null, null));

    ToolOutcome outcome = service.call(CALLER, withApproval(pay("too-much", 8001)));

    assertThat(outcome.status()).isEqualTo(ToolOutcome.Status.NEEDS_APPROVAL);
    assertThat(app.payments("too-much")).isZero();
  }

  @Test
  void aMadeUpApprovalDoesNotOpenTheDailyLimit() {
    UUID agent = UUID.randomUUID();
    release(agent);
    when(approvals.use(any(), any(), any())).thenReturn(new UsedApproval(null, null));
    service.call(CALLER, pay("day-1", 1500, agent));

    ToolOutcome outcome = service.call(CALLER, withApproval(pay("day-2", 1500, agent)));

    assertThat(outcome.status()).isEqualTo(ToolOutcome.Status.NEEDS_APPROVAL);
    assertThat(app.payments("day-2")).isZero();
  }

  @Test
  void aRealActionCannotBringItsOwnApproval() {
    ToolCallRequest call = pay("rehearsed", 8001);
    ToolCallRequest rehearsed =
        new ToolCallRequest(
            call.callId(),
            call.tool(),
            call.arguments(),
            call.run(),
            false,
            null,
            new ToolCallRequest.Rehearsal(Map.of(), true));

    assertThat(service.call(CALLER, rehearsed).status())
        .isEqualTo(ToolOutcome.Status.NEEDS_APPROVAL);
    assertThat(app.payments("rehearsed")).isZero();
  }

  @Test
  void onePersonsAnswerCountsForOneLostTryOnly() {
    app.canLookUp = false;
    app.dropNextRequest = true;
    ToolCallRequest call = pay("lost-twice", 100);
    assertThatThrownBy(() -> service.call(CALLER, call))
        .isInstanceOf(OutcomeUnknownException.class);
    makeFirstTryOld("lost-twice");
    String firstCard = service.call(CALLER, call).action().fingerprint();
    // Like the real one, it knows only the card that the person answered.
    when(approvals.use(any(), any(), any()))
        .thenAnswer(asked -> {
          UseApproval used = asked.getArgument(2);
          boolean fits = used.fingerprint().equals(firstCard);
          return new UsedApproval(fits ? ApprovalVerdict.NEVER_HAPPENED : null, "x");
        });
    ToolCallRequest answered = withApproval(call);
    app.loseNextAnswer = true;
    assertThatThrownBy(() -> service.call(CALLER, answered))
        .isInstanceOf(OutcomeUnknownException.class);
    makeFirstTryOld("lost-twice");

    assertThat(service.call(CALLER, answered).status()).isEqualTo(ToolOutcome.Status.NEEDS_CHECK);
    assertThat(app.payments("lost-twice")).isEqualTo(1);
  }

  @Test
  void aPausedAgentCanDoNothing() {
    UUID paused = UUID.randomUUID();
    release(paused);
    session.inTransaction(
        TENANT,
        () ->
            new ReleaseRepository(jdbc)
                .saveDeployment(TENANT, new Deployment(paused, 1, RunMode.LIVE, true)));

    assertThat(service.call(CALLER, pay("paused", 1, paused)).reason()).contains("paused");
  }

  @Test
  void aTrialSaysWhatWouldHappenAndPaysNothing() {
    assertThat(service.call(CALLER, inTrial(pay("trial-small", 100))).result().toString())
        .contains(ToolOutcome.WOULD_DO);
    assertThat(service.call(CALLER, inTrial(pay("trial-large", 6000))).result().toString())
        .contains(ToolOutcome.WOULD_ASK);
    assertThat(app.payments("trial-small") + app.payments("trial-large")).isZero();
  }

  @Test
  void aCallIdCannotBeReusedForAnotherAmount() {
    service.call(CALLER, pay("fixed", 100));
    assertThatThrownBy(() -> service.call(CALLER, pay("fixed", 101)))
        .isInstanceOf(ConflictException.class);
  }

  private void makeFirstTryOld(String callId) {
    session.inTransaction(
        TENANT,
        () ->
            jdbc.sql(
                    "update tool_call set sent_at = now() - interval '1 minute' where call_id = :id")
                .param("id", callId)
                .update());
  }

  private static ToolCallRequest pay(String callId, int amount) {
    return pay(callId, amount, AGENT);
  }

  private static ToolCallRequest pay(String callId, int amount, UUID agent) {
    RunContext run = new RunContext(UUID.randomUUID(), agent, 1, RunMode.LIVE, false, null, null);
    return new ToolCallRequest(
        callId, "payments.send", Map.of("amount", amount), run, false, null, null);
  }

  private static ToolCallRequest inTrial(ToolCallRequest call) {
    RunContext run = new RunContext(call.run().runId(), AGENT, 1, RunMode.TRIAL, false, null, null);
    return new ToolCallRequest(
        call.callId(), call.tool(), call.arguments(), run, false, null, null);
  }

  private static ToolCallRequest withApproval(ToolCallRequest call) {
    return new ToolCallRequest(
        call.callId(), call.tool(), call.arguments(), call.run(), false, UUID.randomUUID(), null);
  }

  private void release(UUID agent) {
    session.inTransaction(TENANT, () -> saveRelease(new ReleaseRepository(jdbc), agent));
  }

  private static void seed(
      ConnectionRepository connections, ToolRepository tools, ReleaseRepository releases) {
    if (tools.find(TENANT, "payments.send").isPresent()) {
      return;
    }
    Login login = new Login(Login.Method.NONE, null, null, null);
    Connection bank =
        new Connection(
            UUID.randomUUID(), "bank", Connection.Kind.REST, "https://bank.example", login, null);
    connections.save(TENANT, bank);
    Map<String, Object> schema =
        Map.of("type", "object", "properties", Map.of("amount", Map.of("type", "number")));
    Tool.Route route = new Tool.Route("POST", "/payments", List.of(), null, "/x", null);
    tools.save(
        TENANT,
        new Tool(
            "payments.send",
            bank.connectionId(),
            "Pays",
            schema,
            ToolRisk.MONEY,
            false,
            null,
            route));
    saveRelease(releases, AGENT);
  }

  private static void saveRelease(ReleaseRepository releases, UUID agent) {
    SpendLimit limit = new SpendLimit("amount", new BigDecimal(5000), new BigDecimal(2000), "INR");
    ToolGrant grant =
        new ToolGrant("payments.send", Autonomy.ACT, "role:manager", limit, List.of());
    AgentSpec spec =
        new AgentSpec(
            "payer",
            "Payer",
            AgentType.TASK,
            "Pays",
            new ModelChoice(ModelTier.FAST, null),
            null,
            List.of(grant),
            null,
            new Limits(5, 5, 5000, new Money(BigDecimal.TEN, "INR")),
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);
    releases.save(TENANT, new AgentBundle(agent, 1, spec, List.of()), true);
    releases.saveDeployment(TENANT, new Deployment(agent, 1, RunMode.LIVE, false));
  }

  /** A payment app that can lose its answer after paying, or never receive the request. */
  private static final class FakePayments implements AppClient {
    private final Map<String, AtomicInteger> payments = new ConcurrentHashMap<>();
    private volatile boolean loseNextAnswer;
    private volatile boolean dropNextRequest;
    private volatile boolean canLookUp = true;

    @Override
    public Connection.Kind kind() {
      return Connection.Kind.REST;
    }

    @Override
    public AppResult send(Connection connection, PreparedCall call) {
      if (dropNextRequest) {
        dropNextRequest = false;
        throw new OutcomeUnknownException("bank");
      }
      payments
          .computeIfAbsent(call.request().callId(), id -> new AtomicInteger())
          .incrementAndGet();
      if (loseNextAnswer) {
        loseNextAnswer = false;
        throw new OutcomeUnknownException("bank");
      }
      return AppResult.done(Map.of("paid", true));
    }

    @Override
    public AppLookup lookUp(Connection connection, PreparedCall call) {
      if (!canLookUp) {
        return AppLookup.of(AppLookup.Answer.CANNOT_TELL);
      }
      return payments.containsKey(call.request().callId())
          ? new AppLookup(AppLookup.Answer.FOUND, AppResult.done(Map.of("paid", true)))
          : AppLookup.of(AppLookup.Answer.NEVER_HAPPENED);
    }

    private int payments(String callId) {
      AtomicInteger count = payments.get(callId);
      return count == null ? 0 : count.get();
    }
  }
}
