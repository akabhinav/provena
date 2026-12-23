package com.provena.models.completion.service;

import com.provena.contract.completion.RunUsage;
import com.provena.models.completion.model.DailyUsage;
import com.provena.models.completion.repository.UsageTotalsRepository;
import com.provena.platform.tenant.TenantSession;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads usage totals for the monitor page and for single runs. */
@Service
public class ReadUsageService {

  private static final int MOST_DAYS = 366;

  private final TenantSession tenantSession;
  private final UsageTotalsRepository usageTotals;

  public ReadUsageService(TenantSession tenantSession, UsageTotalsRepository usageTotals) {
    this.tenantSession = tenantSession;
    this.usageTotals = usageTotals;
  }

  @Transactional(readOnly = true)
  public List<DailyUsage> daily(UUID tenantId, int days) {
    tenantSession.open(tenantId);
    return usageTotals.find(tenantId, Math.clamp(days, 1, MOST_DAYS));
  }

  @Transactional(readOnly = true)
  public RunUsage ofRun(UUID tenantId, UUID runId) {
    tenantSession.open(tenantId);
    return usageTotals.ofRun(tenantId, runId);
  }
}
