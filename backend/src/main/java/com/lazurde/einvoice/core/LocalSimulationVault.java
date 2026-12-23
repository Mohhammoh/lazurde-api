package com.lazurde.einvoice.core;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.X500NameBuilder;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.pkcs.jcajce.JcaPKCS10CertificationRequestBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Component @Profile("core") @ConditionalOnProperty(name="lazurde.simulation.enabled",havingValue="true")
public class LocalSimulationVault {
    private final Path directory;
    private final char[] password;
    private final SecretKeySpec archiveKey;
    private final SecureRandom random=new SecureRandom();
    private final Provider provider=new BouncyCastleProvider();
    public LocalSimulationVault(@Value("${lazurde.simulation.key-directory}") String dir,
        @Value("${lazurde.simulation.key-password}") String password,
        @Value("${lazurde.simulation.archive-key}") String archiveKey) {
        if(dir.isBlank())throw new IllegalArgumentException("Local vault directory required");
        this.directory=Path.of(dir).toAbsolutePath().normalize();
        if(password.length()<16)throw new IllegalArgumentException("Local vault password must have at least 16 characters");
        this.password=password.toCharArray();
        byte[] key=Base64.getDecoder().decode(archiveKey);
        if(key.length!=32)throw new IllegalArgumentException("Archive key must contain 32 bytes");
        this.archiveKey=new SecretKeySpec(key,"AES");Arrays.fill(key,(byte)0);
    }
    public record Generated(UUID reference,String csrHash,Instant expiresAt) {}
    public Generated generate(UUID entity){
        UUID ref=UUID.randomUUID();
        try {
            Files.createDirectories(directory,PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            if(!Files.getPosixFilePermissions(directory).equals(PosixFilePermissions.fromString("rwx------")))
                throw new IllegalStateException("Vault directory permissions must be 0700");
            var generator=KeyPairGenerator.getInstance("EC",provider);
            generator.initialize(new ECGenParameterSpec("secp256k1"),random);
            var pair=generator.generateKeyPair();
            var subject=new X500NameBuilder(BCStyle.INSTANCE).addRDN(BCStyle.CN,"Synthetic "+entity).build();
            var signer=new JcaContentSignerBuilder("SHA256withECDSA").setProvider(provider).build(pair.getPrivate());
            byte[] csr=new JcaPKCS10CertificationRequestBuilder(subject,pair.getPublic()).build(signer).getEncoded();
            var now=Instant.now();var expiry=now.plus(30,ChronoUnit.DAYS);
            var certBuilder=new JcaX509v3CertificateBuilder(subject,new BigInteger(128,random).abs().add(BigInteger.ONE),
                Date.from(now.minusSeconds(60)),Date.from(expiry),subject,pair.getPublic());
            var cert=new JcaX509CertificateConverter().setProvider(provider).getCertificate(certBuilder.build(
                new JcaContentSignerBuilder("SHA256withECDSA").setProvider(provider).build(pair.getPrivate())));
            var store=KeyStore.getInstance("PKCS12",provider);store.load(null,password);
            store.setKeyEntry("synthetic",pair.getPrivate(),password,new java.security.cert.Certificate[]{cert});
            Path file=directory.resolve(ref+".p12");
            Files.createFile(file,PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            try(OutputStream out=Files.newOutputStream(file)){store.store(out,password);}
            Path request=directory.resolve(ref+".csr");
            Files.createFile(request,PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            Files.write(request,csr);
            return new Generated(ref,sha256(csr),expiry);
        } catch(Exception e){throw new IllegalStateException("Unable to create local synthetic credential",e);}
    }
    public byte[] readCsr(UUID reference){
        try{return Files.readAllBytes(directory.resolve(reference+".csr"));}
        catch(Exception e){throw new IllegalStateException("Unable to read synthetic CSR",e);}
    }
    public void discard(UUID reference){
        try{Files.deleteIfExists(directory.resolve(reference+".p12"));Files.deleteIfExists(directory.resolve(reference+".csr"));}
        catch(Exception e){throw new IllegalStateException("Unable to remove rolled-back local credential",e);}
    }
    public static String sha256(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(GeneralSecurityException e){throw new IllegalStateException(e);}
    }
    public record Sealed(byte[] nonce,byte[] ciphertext) {}
    private byte[] aad(UUID entity,UUID invoice){return (entity+":"+invoice).getBytes(StandardCharsets.UTF_8);}
    public Sealed seal(UUID entity,UUID invoice,byte[] plain){
        try{
            byte[] nonce=new byte[12];random.nextBytes(nonce);
            var cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,archiveKey,new GCMParameterSpec(128,nonce));
            cipher.updateAAD(aad(entity,invoice));return new Sealed(nonce,cipher.doFinal(plain));
        }catch(GeneralSecurityException e){throw new IllegalStateException("Archive encryption failed",e);}
    }
    public byte[] open(UUID entity,UUID invoice,byte[] nonce,byte[] encrypted){
        try{
            var cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,archiveKey,new GCMParameterSpec(128,nonce));
            cipher.updateAAD(aad(entity,invoice));return cipher.doFinal(encrypted);
        }catch(GeneralSecurityException e){throw new IllegalStateException("Archive authentication failed",e);}
    }
}
