package com.provena.runtime.notice.model;

import java.util.UUID;

/** A target as admins see it. A Slack address is a secret, so only its end is shown. */
public record NoticeTargetView(
    UUID targetId, String role, NoticeTarget.Kind kind, String address) {}
