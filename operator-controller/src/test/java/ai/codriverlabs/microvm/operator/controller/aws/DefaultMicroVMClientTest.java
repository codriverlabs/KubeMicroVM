package ai.codriverlabs.microvm.operator.controller.aws;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.lambdamicrovms.LambdaMicrovmsAsyncClient;
import software.amazon.awssdk.services.lambdamicrovms.model.GetMicrovmRequest;
import software.amazon.awssdk.services.lambdamicrovms.model.GetMicrovmResponse;
import software.amazon.awssdk.services.lambdamicrovms.model.RunMicrovmRequest;
import software.amazon.awssdk.services.lambdamicrovms.model.RunMicrovmResponse;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks that DefaultMicroVMClient maps SDK responses onto the operator's
 * response records field by field.
 */
class DefaultMicroVMClientTest {

    private static final String ID = "mvm-0123456789abcdef";
    private static final String ENDPOINT = "https://mvm-0123456789abcdef.lambda-microvm.us-east-1.on.aws";

    @Test
    @DisplayName("runMicroVM maps endpoint and state to their own fields")
    void runMapsEndpointAndState() throws Exception {
        LambdaMicrovmsAsyncClient sdk = mock(LambdaMicrovmsAsyncClient.class);
        when(sdk.runMicrovm(any(RunMicrovmRequest.class))).thenReturn(CompletableFuture.completedFuture(
                RunMicrovmResponse.builder().microvmId(ID).state("PENDING").endpoint(ENDPOINT).build()));

        RunMicroVMResponse r = new DefaultMicroVMClient(sdk)
                .runMicroVM(new RunMicroVMRequest("img-1", null, "arn:aws:iam::123456789012:role/r",
                        null, null, null, null, null, null, null, null, null))
                .get();

        assertEquals(ID, r.microvmId());
        assertEquals(ENDPOINT, r.endpoint());
        assertEquals("PENDING", r.state());
    }

    @Test
    @DisplayName("getMicroVM maps endpoint and state to their own fields")
    void getMapsEndpointAndState() throws Exception {
        LambdaMicrovmsAsyncClient sdk = mock(LambdaMicrovmsAsyncClient.class);
        when(sdk.getMicrovm(any(GetMicrovmRequest.class))).thenReturn(CompletableFuture.completedFuture(
                GetMicrovmResponse.builder().microvmId(ID).state("RUNNING").endpoint(ENDPOINT).build()));

        DescribeMicroVMResponse r = new DefaultMicroVMClient(sdk).getMicroVM(ID).get();

        assertEquals(ID, r.microvmId());
        assertEquals(ENDPOINT, r.endpoint());
        assertEquals("RUNNING", r.state());
    }
}
