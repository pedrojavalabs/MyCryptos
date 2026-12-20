package com.cryptolabs.feed.portfolio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cryptolabs.feed.config.CryptoFeedProperties;
import com.cryptolabs.feed.portfolio.PortfolioService.PortfolioException;
import com.cryptolabs.feed.user.User;
import com.cryptolabs.feed.user.UserRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PortfolioServiceTest {

    private HoldingRepository holdings;
    private PortfolioService service;

    @BeforeEach
    void setUp() throws Exception {
        holdings = mock(HoldingRepository.class);
        UserRepository users = mock(UserRepository.class);
        User alice = new User("alice", "a@b.co", "hash");
        Field id = User.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(alice, 7L);
        when(users.findByUsernameIgnoreCase("alice")).thenReturn(Optional.of(alice));
        when(holdings.save(any(Holding.class))).thenAnswer(inv -> inv.getArgument(0));

        CryptoFeedProperties props = new CryptoFeedProperties(
                "simulated", List.of("BTCUSDT", "ETHUSDT", "ETHBTC"), "wss://x", 1000, 300, 30);
        service = new PortfolioService(holdings, users, props);
    }

    @Test
    void onlyUsdtPairsAreTradable() {
        assertThat(service.tradableAssets()).containsExactly("BTC", "ETH");
    }

    @Test
    void addsNewHoldingForTheSignedInUser() {
        when(holdings.findByUserIdAndAsset(7L, "BTC")).thenReturn(Optional.empty());

        Holding h = service.setQuantity("alice", " btc ", new BigDecimal("0.25"));

        assertThat(h.getUserId()).isEqualTo(7L);
        assertThat(h.getAsset()).isEqualTo("BTC");
        assertThat(h.getQuantity()).isEqualByComparingTo("0.25");
    }

    @Test
    void savingExistingAssetReplacesQuantity() {
        Holding existing = new Holding(7L, "ETH", new BigDecimal("1"));
        when(holdings.findByUserIdAndAsset(7L, "ETH")).thenReturn(Optional.of(existing));

        service.setQuantity("alice", "ETH", new BigDecimal("3.5"));

        assertThat(existing.getQuantity()).isEqualByComparingTo("3.5");
        verify(holdings).save(existing);
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> service.setQuantity("alice", "DOGE", BigDecimal.ONE))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("tracked assets");
        assertThatThrownBy(() -> service.setQuantity("alice", "BTC", BigDecimal.ZERO))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("greater than 0");
        assertThatThrownBy(() -> service.setQuantity("alice", "BTC", new BigDecimal("-1")))
                .isInstanceOf(PortfolioException.class);
        assertThatThrownBy(() -> service.setQuantity("alice", "BTC", new BigDecimal("0.0000000000000000001")))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("18 decimals");
        assertThatThrownBy(() -> service.setQuantity("mallory", "BTC", BigDecimal.ONE))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("Unknown user");
        verify(holdings, never()).save(any());
    }
}
