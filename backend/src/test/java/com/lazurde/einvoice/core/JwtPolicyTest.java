package com.lazurde.einvoice.core;

import org.junit.jupiter.api.*;
import org.springframework.security.oauth2.jwt.*;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class JwtPolicyTest {
    NimbusJwtDecoder decoder;
    @BeforeEach void setup() throws Exception {
        decoder=NimbusJwtDecoder.withPublicKey(TestTokens.KEY.toRSAPublicKey()).build();
        decoder.setJwtValidator(JwtPolicy.validator(TestTokens.ISSUER,"lazurde-api"));
    }
    @Test void acceptsValidToken(){assertEquals("reader",decoder.decode(TestTokens.token("reader")).getSubject());}
    @Test void rejectsWrongIssuer(){assertThrows(JwtException.class,()->decoder.decode(TestTokens.token(TestTokens.KEY,"reader","https://wrong.example.test","lazurde-api",Instant.now().plusSeconds(300))));}
    @Test void rejectsWrongAudience(){assertThrows(JwtException.class,()->decoder.decode(TestTokens.token(TestTokens.KEY,"reader",TestTokens.ISSUER,"other-api",Instant.now().plusSeconds(300))));}
    @Test void rejectsExpiredToken(){assertThrows(JwtException.class,()->decoder.decode(TestTokens.token(TestTokens.KEY,"reader",TestTokens.ISSUER,"lazurde-api",Instant.now().minusSeconds(300))));}
    @Test void rejectsMissingExpiry(){assertThrows(JwtException.class,()->decoder.decode(TestTokens.token(TestTokens.KEY,"reader",TestTokens.ISSUER,"lazurde-api",null)));}
    @Test void rejectsWrongSignature(){assertThrows(JwtException.class,()->decoder.decode(TestTokens.token(TestTokens.key(),"reader",TestTokens.ISSUER,"lazurde-api",Instant.now().plusSeconds(300))));}
    @Test void rejectsMissingSubject(){assertThrows(JwtException.class,()->decoder.decode(TestTokens.token(TestTokens.KEY,null,TestTokens.ISSUER,"lazurde-api",Instant.now().plusSeconds(300))));}
    @Test void rejectsMalformedToken(){assertThrows(JwtException.class,()->decoder.decode("not-a-token"));}
}
