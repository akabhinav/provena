package com.provena.tools.connection.service;

import com.provena.platform.error.InvalidRequestException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.http.OutsideAddressCheck;
import com.provena.platform.secret.SecretBox;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.spec.SpecJson;
import com.provena.tools.connection.client.SignInClient;
import com.provena.tools.connection.client.SignInClient.Introduced;
import com.provena.tools.connection.model.AppTokens;
import com.provena.tools.connection.model.Connection;
import com.provena.tools.connection.model.ConnectionView;
import com.provena.tools.connection.model.NewSignIn;
import com.provena.tools.connection.model.NewSignIn.Registration;
import com.provena.tools.connection.model.OpenSignIn;
import com.provena.tools.connection.model.SignInPage;
import com.provena.tools.connection.model.SignInPlace;
import com.provena.tools.connection.model.SignInReturn;
import com.provena.tools.connection.repository.ConnectionRepository;
import com.provena.tools.connection.repository.SignInRepository;
import com.provena.tools.connection.repository.SignInRepository.Entry;
import com.provena.tools.connection.rules.SignInRules;
import java.net.URI;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Lets an admin connect an app by signing in at its own page, instead of copying a key. */
@Service
public class SignInService {

  private static final Duration TIME_TO_SIGN_IN = Duration.ofMinutes(15);
  private static final int SECRET_BYTES = 32;

  private final SignInRepository signInRepository;
  private final ConnectionRepository connectionRepository;
  private final TenantSession tenantSession;
  private final SignInClient signInClient;
  private final SaveSignInService saveSignInService;
  private final SecretBox secretBox;
  private final OutsideAddressCheck addressCheck;
  private final SecureRandom random = new SecureRandom();

  public SignInService(
      SignInRepository signInRepository,
      ConnectionRepository connectionRepository,
      TenantSession tenantSession,
      SignInClient signInClient,
      SaveSignInService saveSignInService,
      SecretBox secretBox,
      OutsideAddressCheck addressCheck) {
    this.signInRepository = signInRepository;
    this.connectionRepository = connectionRepository;
    this.tenantSession = tenantSession;
    this.signInClient = signInClient;
    this.saveSignInService = saveSignInService;
    this.secretBox = secretBox;
    this.addressCheck = addressCheck;
  }

  /** For a new app. The answer is the page where the admin signs in. */
  public SignInPage begin(Caller caller, NewSignIn wanted) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    addressCheck.requireOutside(URI.create(wanted.address()));
    Introduced introduced = introduce(wanted);
    return leave(
        caller,
        new OpenSignIn(wanted, introduced.place(), introduced.clientSecret(), randomText(), null));
  }

  /** For an app whose rights have ended. Its tools and their settings stay as they are. */
  public SignInPage beginAgain(Caller caller, UUID connectionId) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    Connection known =
        tenantSession
            .inTransaction(
                caller.tenantId(), () -> connectionRepository.find(caller.tenantId(), connectionId))
            .filter(connection -> connection.login().place() != null)
            .orElseThrow(() -> new NotFoundException("The connection"));
    String secret = secretBox.unlockText(caller.tenantId(), known.lockedSecret());
    String clientSecret = SpecJson.read(secret, AppTokens.class).clientSecret();
    NewSignIn wanted = new NewSignIn(known.name(), known.kind(), known.address(), null, null);
    return leave(
        caller,
        new OpenSignIn(wanted, known.login().place(), clientSecret, randomText(), connectionId));
  }

  /** The admin is back from the page of the app. */
  public ConnectionView finish(Caller caller, SignInReturn answer) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    UUID tenantId = caller.tenantId();
    String stateHash = SignInRules.hash(answer.state());
    byte[] locked =
        tenantSession
            .inTransaction(
                tenantId, () -> signInRepository.take(tenantId, caller.userId(), stateHash))
            .orElseThrow(
                () -> new InvalidRequestException("This sign-in is too old. Please start again"));
    OpenSignIn open = SpecJson.read(secretBox.unlockText(tenantId, locked), OpenSignIn.class);
    String code = SignInRules.codeIn(answer, open.place());
    AppTokens tokens = signInClient.fetch(open.place(), open.clientSecret(), code, open.proof());
    return saveSignInService.save(caller, open, tokens);
  }

  private SignInPage leave(Caller caller, OpenSignIn open) {
    String state = randomText();
    byte[] locked = secretBox.lockText(caller.tenantId(), SpecJson.write(open));
    Entry entry = new Entry(SignInRules.hash(state), locked);
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> signInRepository.save(caller.tenantId(), caller.userId(), entry, TIME_TO_SIGN_IN));
    return new SignInPage(
        SignInRules.pageOf(open.place(), signInClient.back(), state, open.proof()));
  }

  private Introduced introduce(NewSignIn wanted) {
    Registration own = wanted.registration();
    if (own == null || own.signInUrl() == null || own.tokenUrl() == null) {
      if (wanted.kind() != Connection.Kind.MCP) {
        throw new InvalidRequestException("Enter the addresses for signing in and for tokens");
      }
      return signInClient.introduce(wanted.address(), own);
    }
    addressCheck.requireOutside(URI.create(own.signInUrl()));
    addressCheck.requireOutside(URI.create(own.tokenUrl()));
    SignInPlace place =
        new SignInPlace(
            own.signInUrl(), own.tokenUrl(), own.clientId(), own.scope(), null, null, false);
    return new Introduced(place, own.clientSecret());
  }

  private String randomText() {
    byte[] bytes = new byte[SECRET_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
