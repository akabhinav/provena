package com.provena.models.completion.service;

import com.provena.models.completion.model.DailyUsage;
import com.provena.models.completion.repository.DailyUsageRepository;
import com.provena.platform.tenant.TenantSession;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads usage totals for the monitor page. */
@Service
public class ReadUsageService {

  private static final int MOST_DAYS = 366;

  private final TenantSession tenantSession;
  private final DailyUsageRepository dailyUsageRepository;

  public ReadUsageService(TenantSession tenantSession, DailyUsageRepository dailyUsageRepository) {
    this.tenantSession = tenantSession;
    this.dailyUsageRepository = dailyUsageRepository;
  }

  @Transactional(readOnly = true)
  public List<DailyUsage> daily(UUID tenantId, int days) {
    tenantSession.open(tenantId);
    return dailyUsageRepository.find(tenantId, Math.clamp(days, 1, MOST_DAYS));
  }
}
