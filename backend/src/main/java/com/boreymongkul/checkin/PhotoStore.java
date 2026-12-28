package com.boreymongkul.checkin;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Saves photos, and makes the links that open them. Only people who may see a photo get its link,
 * and the link stops working after 6 hours or when the server restarts.
 */
@Component
class PhotoStore {
  record Photo(String contentType, byte[] data) {}

  private static final Pattern IMAGE = Pattern.compile("^data:image/(jpeg|png);base64,(.+)$");
  private static final int MAX_LENGTH = 3_000_000;
  private static final Duration LINK_LIFE = Duration.ofHours(6);

  private final JdbcClient db;
  private final SecretKeySpec key;

  PhotoStore(JdbcClient db) {
    this.db = db;
    byte[] secret = new byte[32];
    new SecureRandom().nextBytes(secret);
    key = new SecretKeySpec(secret, "HmacSHA256");
  }

  /** Takes the picture as a data: address, the way the page sends it. */
  UUID save(String dataUrl) {
    if (dataUrl.length() > MAX_LENGTH) throw new RuleException("រូបធំពេក");
    var m = IMAGE.matcher(dataUrl);
    if (!m.matches()) throw new RuleException("រូបមិនត្រឹមត្រូវ");
    byte[] data;
    try {
      data = Base64.getDecoder().decode(m.group(2));
    } catch (IllegalArgumentException e) {
      throw new RuleException("រូបមិនត្រឹមត្រូវ");
    }
    UUID id = UUID.randomUUID();
    db.sql("INSERT INTO photos (id, content_type, data) VALUES (:id, :type, :data)")
        .param("id", id).param("type", "image/" + m.group(1)).param("data", data).update();
    return id;
  }

  void delete(UUID id) {
    db.sql("DELETE FROM photos WHERE id = :id").param("id", id).update();
  }

  String link(UUID id) {
    if (id == null) return "";
    long until = Instant.now().plus(LINK_LIFE).getEpochSecond();
    return "/api/photos/" + id + "?until=" + until + "&sign=" + sign(id, until);
  }

  Optional<Photo> open(UUID id, long until, String sign) {
    boolean good = MessageDigest.isEqual(sign(id, until).getBytes(StandardCharsets.UTF_8), sign.getBytes(StandardCharsets.UTF_8));
    if (!good || Instant.now().getEpochSecond() > until) return Optional.empty();
    return db.sql("SELECT content_type, data FROM photos WHERE id = :id").param("id", id)
        .query((rs, i) -> new Photo(rs.getString("content_type"), rs.getBytes("data"))).optional();
  }

  private String sign(UUID id, long until) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(key);
      return HexFormat.of().formatHex(mac.doFinal((id + "|" + until).getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }
}
