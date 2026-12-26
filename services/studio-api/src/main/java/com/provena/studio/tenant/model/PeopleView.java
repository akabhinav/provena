package com.provena.studio.tenant.model;

import java.util.List;

/** The accounts of a company. Some companies manage them only in their own sign-in system. */
public record PeopleView(boolean isManagedHere, List<Colleague> people) {}
