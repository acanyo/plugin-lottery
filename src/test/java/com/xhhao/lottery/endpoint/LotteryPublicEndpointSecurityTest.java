package com.xhhao.lottery.endpoint;

import com.xhhao.lottery.entity.LotteryActivity;
import com.xhhao.lottery.entity.LotteryParticipant;
import com.xhhao.lottery.service.EmailVerificationService;
import com.xhhao.lottery.service.LotteryService;
import com.xhhao.lottery.service.SettingConfigGetter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunctions;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Metadata;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LotteryPublicEndpointSecurityTest {

    private LotteryService lotteryService;
    private EmailVerificationService emailVerificationService;
    private SettingConfigGetter settingConfigGetter;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        lotteryService = mock(LotteryService.class);
        emailVerificationService = mock(EmailVerificationService.class);
        settingConfigGetter = mock(SettingConfigGetter.class);

        var endpoint = new LotteryPublicEndpoint(lotteryService, emailVerificationService, settingConfigGetter);
        client = WebTestClient.bindToRouterFunction(
            RouterFunctions.nest(
                RequestPredicates.path("/apis/api.lottery.xhhao.com/v1alpha1"),
                endpoint.endpoint()
            )
        ).build();
    }

    @Test
    @SuppressWarnings("unchecked")
    void getActivityMustMaskWinnersAndStripSourceTokenAndDrawSource() {
        var activity = new LotteryActivity();
        var metadata = new Metadata();
        metadata.setName("lottery-test");
        activity.setMetadata(metadata);

        var spec = new LotteryActivity.LotteryActivitySpec();
        spec.setTitle("测试抽奖");
        activity.setSpec(spec);

        var w1 = new LotteryActivity.Winner();
        w1.setIdentifier("13812345678");
        w1.setPrizeName("一等奖");
        w1.setWinTime(Instant.parse("2026-06-01T00:00:00Z"));
        w1.setSourceToken("a".repeat(64));
        w1.setDrawSource("MANUAL");

        var w2 = new LotteryActivity.Winner();
        w2.setIdentifier("13899995678");
        w2.setPrizeName("二等奖");
        w2.setWinTime(Instant.parse("2026-06-01T00:00:01Z"));
        w2.setSourceToken("b".repeat(64));
        w2.setDrawSource("RANDOM");

        var w3 = new LotteryActivity.Winner();
        w3.setIdentifier("alice@example.com");
        w3.setPrizeName("三等奖");
        w3.setWinTime(Instant.parse("2026-06-01T00:00:02Z"));
        w3.setSourceToken("c".repeat(64));
        w3.setDrawSource("RANDOM");

        var w4 = new LotteryActivity.Winner();
        w4.setIdentifier("user_13987654321");
        w4.setPrizeName("纪念奖");
        w4.setWinTime(Instant.parse("2026-06-01T00:00:03Z"));
        w4.setSourceToken("d".repeat(64));

        var status = new LotteryActivity.LotteryActivityStatus();
        status.setState(LotteryActivity.State.DRAWN);
        status.setParticipantCount(100);
        status.setWinners(List.of(w1, w2, w3, w4));
        activity.setStatus(status);

        when(lotteryService.getActivity("lottery-test")).thenReturn(Mono.just(activity));

        client.get().uri("/apis/api.lottery.xhhao.com/v1alpha1/lotteries/lottery-test")
            .exchange()
            .expectStatus().isOk()
            .expectBody(Map.class)
            .consumeWith(res -> {
                Map<String, Object> body = res.getResponseBody();
                assertTrue(body != null);
                List<Map<String, Object>> winners = (List<Map<String, Object>>) body.get("winners");
                assertEquals(4, winners.size());

                assertEquals("138******78", winners.get(0).get("identifier"));
                assertEquals("138******78 #2", winners.get(1).get("identifier"));
                assertEquals("al***e@example.com", winners.get(2).get("identifier"));
                assertEquals("user_139******21", winners.get(3).get("identifier"));

                for (Map<String, Object> w : winners) {
                    assertFalse(w.containsKey("sourceToken"), "公开接口不得返回 sourceToken");
                    assertFalse(w.containsKey("drawSource"), "公开接口不得返回 drawSource");
                }
            });

        // 原始对象不可被原地修改
        assertEquals("13812345678", w1.getIdentifier());
        assertEquals("a".repeat(64), w1.getSourceToken());
    }

    @Test
    @SuppressWarnings("unchecked")
    void recoverMustRejectMissingOrInvalidVerificationCode() {
        client.post().uri("/apis/api.lottery.xhhao.com/v1alpha1/lotteries/lottery-test/recover")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("email", "alice@example.com"))
            .exchange()
            .expectStatus().isOk()
            .expectBody(Map.class)
            .consumeWith(res -> {
                Map<String, Object> body = res.getResponseBody();
                assertEquals(Boolean.FALSE, body.get("success"));
                assertNull(body.get("token"));
                assertEquals(Boolean.TRUE, body.get("needVerification"));
            });

        verifyNoInteractions(lotteryService);

        when(emailVerificationService.verifyCode("alice@example.com", "lottery-test", "000000"))
            .thenReturn(Mono.just(false));

        client.post().uri("/apis/api.lottery.xhhao.com/v1alpha1/lotteries/lottery-test/recover")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("email", "alice@example.com", "verificationCode", "000000"))
            .exchange()
            .expectStatus().isOk()
            .expectBody(Map.class)
            .consumeWith(res -> {
                Map<String, Object> body = res.getResponseBody();
                assertEquals(Boolean.FALSE, body.get("success"));
                assertNull(body.get("token"));
            });

        verifyNoInteractions(lotteryService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void recoverSucceedsWithValidVerificationCode() {
        when(emailVerificationService.verifyCode("alice@example.com", "lottery-test", "123456"))
            .thenReturn(Mono.just(true));
        var participant = new LotteryParticipant();
        var pSpec = new LotteryParticipant.LotteryParticipantSpec();
        pSpec.setToken("tok-valid");
        participant.setSpec(pSpec);
        when(lotteryService.findByActivityAndEmail("lottery-test", "alice@example.com"))
            .thenReturn(Mono.just(participant));

        client.post().uri("/apis/api.lottery.xhhao.com/v1alpha1/lotteries/lottery-test/recover")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("email", "alice@example.com", "verificationCode", "123456"))
            .exchange()
            .expectStatus().isOk()
            .expectBody(Map.class)
            .consumeWith(res -> {
                Map<String, Object> body = res.getResponseBody();
                assertEquals(Boolean.TRUE, body.get("success"));
                assertEquals("tok-valid", body.get("token"));
            });
    }
}
