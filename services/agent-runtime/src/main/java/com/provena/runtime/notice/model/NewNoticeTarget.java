package com.provena.runtime.notice.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** What an admin enters to have a role told about decisions. */
public record NewNoticeTarget(
    @NotBlank String role, NoticeTarget.@NotNull Kind kind, @NotBlank String address) {}
