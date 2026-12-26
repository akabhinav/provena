package com.provena.studio.tenant.service;

import com.provena.platform.audit.repository.AuditRepository;
import com.provena.platform.error.ConflictException;
import com.provena.platform.error.NotFoundException;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.platform.security.Caller;
import com.provena.platform.security.RoleRules;
import com.provena.platform.security.Roles;
import com.provena.platform.tenant.TenantSession;
import com.provena.studio.tenant.client.SignInServerClient;
import com.provena.studio.tenant.model.ChangePerson;
import com.provena.studio.tenant.model.Colleague;
import com.provena.studio.tenant.model.InvitePerson;
import com.provena.studio.tenant.model.PeopleView;
import com.provena.studio.tenant.model.SignInUser;
import com.provena.studio.tenant.repository.PersonRepository;
import com.provena.studio.tenant.rules.PeopleRules;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Lets an admin decide who may sign in and what they may do. */
@Service
public class PeopleService {

  private static final Logger log = LoggerFactory.getLogger(PeopleService.class);

  private final SignInServerClient signInServerClient;
  private final PersonRepository personRepository;
  private final AuditRepository auditRepository;
  private final TenantSession tenantSession;

  public PeopleService(
      SignInServerClient signInServerClient,
      PersonRepository personRepository,
      AuditRepository auditRepository,
      TenantSession tenantSession) {
    this.signInServerClient = signInServerClient;
    this.personRepository = personRepository;
    this.auditRepository = auditRepository;
    this.tenantSession = tenantSession;
  }

  public PeopleView read(Caller caller) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    if (!signInServerClient.isUsed()) {
      return new PeopleView(false, List.of());
    }
    List<Colleague> people =
        signInServerClient.findAll(caller.tenantId()).stream()
            .filter(user -> user.belongsTo(caller.tenantId()))
            .map(user -> PeopleRules.toColleague(user, signInServerClient.rolesOf(user.id())))
            .sorted(Comparator.comparing(Colleague::name))
            .toList();
    return new PeopleView(true, people);
  }

  public Colleague invite(Caller caller, InvitePerson request) {
    requireManagedHere(caller);
    PeopleRules.requireGivable(request.roles());
    UUID userId = signInServerClient.add(SignInUser.invited(caller.tenantId(), request));
    signInServerClient.giveRoles(userId, request.roles());
    note(caller, "person.invite", userId, request.roles());
    sendFirstMail(userId);
    return show(userId);
  }

  /** For somebody whose first message was lost or got too old. */
  public void inviteAgain(Caller caller, UUID userId) {
    requireManagedHere(caller);
    requireColleague(caller, userId);
    signInServerClient.sendInvitation(userId);
  }

  public Colleague change(Caller caller, UUID userId, ChangePerson request) {
    requireManagedHere(caller);
    PeopleRules.requireGivable(request.roles());
    PeopleRules.requireAdminStays(caller, userId, request);
    SignInUser user = requireColleague(caller, userId);
    List<String> before = signInServerClient.rolesOf(userId);
    // What a person loses goes first, so a failure in between never leaves too many rights.
    signInServerClient.takeRoles(userId, PeopleRules.missingIn(request.roles(), before));
    if (user.enabled() != request.isActive()) {
      signInServerClient.save(user.withEnabled(request.isActive()));
    }
    if (!request.isActive()) {
      signInServerClient.signOut(userId);
    }
    signInServerClient.giveRoles(userId, PeopleRules.missingIn(before, request.roles()));
    note(caller, request.isActive() ? "person.change" : "person.block", userId, request.roles());
    return show(userId);
  }

  /** Deletes the account and the name. The log keeps only an ID that leads to nobody any more. */
  public void delete(Caller caller, UUID userId) {
    requireManagedHere(caller);
    if (caller.userId().equals(userId.toString())) {
      throw new ConflictException("last_admin", "Another admin must delete your account");
    }
    requireColleague(caller, userId);
    signInServerClient.delete(userId);
    tenantSession.inTransaction(
        caller.tenantId(), () -> personRepository.delete(caller.tenantId(), userId));
    note(caller, "person.delete", userId, List.of());
  }

  /** The account is there already. An admin can send the message again when the mail works. */
  private void sendFirstMail(UUID userId) {
    try {
      signInServerClient.sendInvitation(userId);
    } catch (TryAgainLaterException failure) {
      log.warn("The invitation of {} could not be sent", userId, failure);
    }
  }

  private Colleague show(UUID userId) {
    return PeopleRules.toColleague(
        signInServerClient.find(userId), signInServerClient.rolesOf(userId));
  }

  /** People of other companies are on the same server. Here they look as if they did not exist. */
  private SignInUser requireColleague(Caller caller, UUID userId) {
    SignInUser user = signInServerClient.find(userId);
    if (!user.belongsTo(caller.tenantId())) {
      throw new NotFoundException("The person");
    }
    return user;
  }

  private void requireManagedHere(Caller caller) {
    RoleRules.requireAny(caller, Roles.ADMIN);
    if (!signInServerClient.isUsed()) {
      throw new ConflictException(
          "managed_elsewhere", "Your company manages people in its own sign-in system");
    }
  }

  private void note(Caller caller, String action, UUID userId, List<String> roles) {
    tenantSession.inTransaction(
        caller.tenantId(),
        () -> auditRepository.add(caller, action, userId.toString(), Map.of("roles", roles)));
  }
}
