package com.ecomm.backend.service;

import java.time.Instant;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

  private final JwtEncoder encoder;

  public JwtService(@Value("${app.jwt.secret-base64}") String secretBase64) {
    byte[] key = Base64.getDecoder().decode(secretBase64);
    SecretKeySpec signingKey = new SecretKeySpec(key, "HmacSHA256");

    this.encoder = NimbusJwtEncoder.withSecretKey(signingKey)
      .algorithm(MacAlgorithm.HS256)
      .build();
  }

  public String issueToken(Long userId, long version) {
    Instant now = Instant.now();

    JwtClaimsSet claims = JwtClaimsSet.builder()
      .issuer("ecomm-backend")
      .subject(userId.toString())
      .claim("session", Long.toString(version))
      .issuedAt(now)
      .expiresAt(now.plusSeconds(900))
      .build();

    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

    return encoder
      .encode(JwtEncoderParameters.from(header, claims))
      .getTokenValue();
  }
}
