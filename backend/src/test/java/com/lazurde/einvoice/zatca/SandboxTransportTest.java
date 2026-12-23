package com.lazurde.einvoice.zatca;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.lazurde.einvoice.zatca.SandboxTransport.*;

class SandboxTransportTest {
    private final com.fasterxml.jackson.databind.JsonNode fixture=new ObjectMapper().createObjectNode().put("synthetic",true);
    @Test void onlySimulationPathsAndNoAutomaticAcceptance(){
        var paths=new ArrayList<String>();
        var client=new SandboxTransport(r->{
            assertEquals("https",r.uri().getScheme());
            assertEquals("gw-fatoora.zatca.gov.sa",r.uri().getHost());
            assertTrue(r.uri().getPath().startsWith("/e-invoicing/simulation/"));
            paths.add(r.uri().getPath());
            return new Receipt(State.RESPONSE_RECEIVED,400,new byte[0]);
        });
        for(var op:Operation.values())
            assertEquals(400,client.post(op,fixture,Map.of(op==Operation.ONBOARD?"OTP":"Authorization","synthetic")).httpStatus());
        assertEquals(5,new HashSet<>(paths).size());
    }
    @Test void missingCredentialOrRedirectHeaderFailsBeforeExchange(){
        var client=new SandboxTransport(r->{throw new AssertionError();});
        assertThrows(IllegalArgumentException.class,()->client.post(Operation.CLEAR,fixture,Map.of()));
        assertThrows(IllegalArgumentException.class,()->client.post(Operation.CHECK,fixture,Map.of("Host","elsewhere")));
    }
    @Test void timeoutIsUnknownAndDoesNotResend(){
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var client=new SandboxTransport(r->{calls.incrementAndGet();throw new java.net.http.HttpTimeoutException("synthetic");});
        assertEquals(State.OUTCOME_UNKNOWN,client.post(Operation.REPORT,fixture,Map.of("Authorization","synthetic")).state());
        assertEquals(1,calls.get());
    }
}
