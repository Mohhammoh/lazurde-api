package com.lazurde.einvoice.core;

import java.time.Instant;
import java.util.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;

final class TestTokens {
    static final String ISSUER="https://identity.example.test/realms/test";
    static final RSAKey KEY=key();
    static RSAKey key(){try{return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();}catch(Exception e){throw new IllegalStateException(e);}}
    static String token(String subject){return token(KEY,subject,ISSUER,"lazurde-api",Instant.now().plusSeconds(300));}
    static String token(RSAKey key,String subject,String issuer,String audience,Instant expiry){
        try {
            var claims=new JWTClaimsSet.Builder().subject(subject).issuer(issuer).audience(audience).issueTime(Date.from(Instant.now().minusSeconds(600)));
            if(expiry!=null)claims.expirationTime(Date.from(expiry));
            var jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),claims.build());
            jwt.sign(new RSASSASigner(key));return jwt.serialize();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
