package com.lazurde.einvoice.zatca;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Set;

/**
 * Explicit, unregistered adapter for approved FATOORA simulation requests.
 * The caller owns contract-specific JSON and short-lived credential headers.
 * An HTTP reply is never regulatory evidence by itself.
 */
public final class SandboxTransport {
    private static final String BASE="https://gw-fatoora.zatca.gov.sa/e-invoicing/simulation/";
    public enum Operation {
        ONBOARD("compliance"), CHECK("compliance/invoices"), ISSUE("production/csids"),
        CLEAR("invoices/clearance/single"), REPORT("invoices/reporting/single");
        private final URI endpoint;
        Operation(String path){endpoint=URI.create(BASE+path);}
    }
    public enum State { RESPONSE_RECEIVED, OUTCOME_UNKNOWN }
    public record Receipt(State state,int httpStatus,byte[] body){
        @Override public String toString(){return "Sandbox receipt "+state+" HTTP "+httpStatus;}
    }
    @FunctionalInterface interface Exchange {
        Receipt send(HttpRequest request) throws IOException,InterruptedException;
    }
    private final Exchange exchange;
    SandboxTransport(Exchange exchange){this.exchange=exchange;}

    public static SandboxTransport forAuthorizedSimulation(){
        var client=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(10)).build();
        return new SandboxTransport(request->{
            var response=client.send(request,HttpResponse.BodyHandlers.ofInputStream());
            try(var stream=response.body()){
                byte[] bytes=stream.readNBytes(4_000_001);
                if(bytes.length>4_000_000)throw new IOException("Oversized response");
                return new Receipt(State.RESPONSE_RECEIVED,response.statusCode(),bytes);
            }
        });
    }

    public Receipt post(Operation operation,JsonNode approvedBody,java.util.Map<String,String> headers){
        if(approvedBody==null||!approvedBody.isObject()||approvedBody.isEmpty())throw new IllegalArgumentException("Missing request");
        var permitted=Set.of("authorization","otp","accept-language","accept-version","clearance-status");
        var request=HttpRequest.newBuilder(operation.endpoint).timeout(Duration.ofSeconds(30))
            .header("Content-Type","application/json").header("Accept","application/json");
        var names=new java.util.HashSet<String>();
        for(var entry:headers.entrySet()){
            var key=entry.getKey().toLowerCase(java.util.Locale.ROOT);
            if(!permitted.contains(key)||!names.add(key)||entry.getValue().isBlank()||
                entry.getValue().chars().anyMatch(c->c<32||c>126))
                throw new IllegalArgumentException("Invalid simulation header");
            request.header(key,entry.getValue());
        }
        if(!names.contains(operation==Operation.ONBOARD?"otp":"authorization"))
            throw new IllegalArgumentException("Missing simulation credential");
        try{
            return exchange.send(request.POST(HttpRequest.BodyPublishers.ofString(approvedBody.toString())).build());
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
        }catch(IOException uncertain){
            // Reconciliation must precede a resubmission.
        }
        return new Receipt(State.OUTCOME_UNKNOWN,0,new byte[0]);
    }
}
