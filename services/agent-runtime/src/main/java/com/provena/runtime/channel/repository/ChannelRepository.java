package com.provena.runtime.channel.repository;

import com.provena.runtime.channel.model.Channel;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Stores channels. */
@Repository
public class ChannelRepository {

  private final JdbcClient jdbc;

  public ChannelRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void save(UUID tenantId, Channel channel) {
    jdbc.sql(
            """
            insert into channel
              (tenant_id, channel_id, agent_id, kind, name, secret, bot_token, allowed_senders,
               most_per_day, account)
            values (:tenantId, :channelId, :agentId, :kind, :name, :secret, :botToken,
                    string_to_array(:allowedSenders, ','), :mostPerDay, :account)
            """)
        .param("tenantId", tenantId)
        .param("channelId", channel.channelId())
        .param("agentId", channel.agentId())
        .param("kind", channel.kind().name())
        .param("name", channel.name())
        .param("secret", channel.lockedSecret())
        .param("botToken", channel.lockedBotToken(), Types.BINARY)
        .param("allowedSenders", String.join(",", channel.allowedSenders()))
        .param("mostPerDay", channel.mostPerDay(), Types.INTEGER)
        .param("account", channel.account(), Types.VARCHAR)
        .update();
    jdbc.sql("insert into channel_directory (channel_id, tenant_id) values (:channelId, :tenantId)")
        .param("channelId", channel.channelId())
        .param("tenantId", tenantId)
        .update();
  }

  /** The only question that we can answer before we know the tenant. */
  public Optional<UUID> findTenant(UUID channelId) {
    return jdbc.sql("select tenant_id from channel_directory where channel_id = :channelId")
        .param("channelId", channelId)
        .query(UUID.class)
        .optional();
  }

  public Optional<Channel> find(UUID tenantId, UUID channelId) {
    return jdbc.sql("select * from channel where tenant_id = :tenantId and channel_id = :channelId")
        .param("tenantId", tenantId)
        .param("channelId", channelId)
        .query(ChannelRepository::toChannel)
        .optional();
  }

  public List<Channel> findAll(UUID tenantId) {
    return jdbc.sql("select * from channel where tenant_id = :tenantId order by created_at")
        .param("tenantId", tenantId)
        .query(ChannelRepository::toChannel)
        .list();
  }

  public boolean delete(UUID tenantId, UUID channelId) {
    int deleted =
        jdbc.sql("delete from channel where tenant_id = :tenantId and channel_id = :channelId")
            .param("tenantId", tenantId)
            .param("channelId", channelId)
            .update();
    jdbc.sql(
            "delete from channel_directory where tenant_id = :tenantId and channel_id = :channelId")
        .param("tenantId", tenantId)
        .param("channelId", channelId)
        .update();
    return deleted == 1;
  }

  private static Channel toChannel(ResultSet row, int number) throws SQLException {
    String[] senders = (String[]) row.getArray("allowed_senders").getArray();
    return new Channel(
        row.getObject("channel_id", UUID.class),
        row.getObject("agent_id", UUID.class),
        Channel.Kind.valueOf(row.getString("kind")),
        row.getString("name"),
        row.getBytes("secret"),
        row.getBytes("bot_token"),
        Arrays.stream(senders).filter(sender -> !sender.isBlank()).toList(),
        row.getObject("most_per_day", Integer.class),
        row.getString("account"));
  }
}
