package com.provena.studio.tenant.model;

import java.util.List;

/**
 * What every agent of the company must follow.
 *
 * @param behind the names of agents at work whose version was made with other rules
 */
public record CompanyRules(String text, List<String> behind) {}
