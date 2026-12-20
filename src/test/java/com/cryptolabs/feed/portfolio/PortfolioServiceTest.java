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
    void firstBuyCreatesHoldingForTheSignedInUser() {
        when(holdings.findForUpdate(7L, "BTC")).thenReturn(Optional.empty());
        when(holdings.saveAndFlush(any(Holding.class))).thenAnswer(inv -> inv.getArgument(0));

        Holding h = service.buy("alice", " btc ", new BigDecimal("0.25"));

        assertThat(h.getUserId()).isEqualTo(7L);
        assertThat(h.getAsset()).isEqualTo("BTC");
        assertThat(h.getQuantity()).isEqualByComparingTo("0.25");
    }

    @Test
    void buyAddsToExistingHolding() {
        Holding existing = new Holding(7L, "ETH", new BigDecimal("1"));
        when(holdings.findForUpdate(7L, "ETH")).thenReturn(Optional.of(existing));

        service.buy("alice", "ETH", new BigDecimal("2.5"));

        assertThat(existing.getQuantity()).isEqualByComparingTo("3.5");
        verify(holdings).save(existing);
    }

    @Test
    void sellDecreasesHolding() {
        Holding existing = new Holding(7L, "ETH", new BigDecimal("3.5"));
        when(holdings.findForUpdate(7L, "ETH")).thenReturn(Optional.of(existing));

        BigDecimal left = service.sell("alice", "eth", new BigDecimal("1.25"));

        assertThat(left).isEqualByComparingTo("2.25");
        assertThat(existing.getQuantity()).isEqualByComparingTo("2.25");
        verify(holdings).save(existing);
        verify(holdings, never()).delete(any());
    }

    @Test
    void sellingEverythingClosesTheHolding() {
        Holding existing = new Holding(7L, "BTC", new BigDecimal("0.5"));
        when(holdings.findForUpdate(7L, "BTC")).thenReturn(Optional.of(existing));

        BigDecimal left = service.sell("alice", "BTC", new BigDecimal("0.50"));

        assertThat(left.signum()).isZero();
        verify(holdings).delete(existing);
    }

    @Test
    void cannotSellMoreThanHeldOrWhatIsNotHeld() {
        Holding existing = new Holding(7L, "BTC", new BigDecimal("0.5"));
        when(holdings.findForUpdate(7L, "BTC")).thenReturn(Optional.of(existing));
        when(holdings.findForUpdate(7L, "ETH")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.sell("alice", "BTC", new BigDecimal("0.6")))
                .isInstanceOf(PortfolioException.class).hasMessage("You only hold 0.5 BTC");
        assertThatThrownBy(() -> service.sell("alice", "ETH", BigDecimal.ONE))
                .isInstanceOf(PortfolioException.class).hasMessage("You don't hold any ETH");
        assertThat(existing.getQuantity()).isEqualByComparingTo("0.5");
        verify(holdings, never()).save(any());
        verify(holdings, never()).delete(any());
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> service.buy("alice", "DOGE", BigDecimal.ONE))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("tracked assets");
        assertThatThrownBy(() -> service.buy("alice", "BTC", BigDecimal.ZERO))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("greater than 0");
        assertThatThrownBy(() -> service.sell("alice", "BTC", new BigDecimal("-1")))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("greater than 0");
        assertThatThrownBy(() -> service.buy("alice", "BTC", new BigDecimal("0.0000000000000000001")))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("18 decimals");
        assertThatThrownBy(() -> service.sell("alice", null, BigDecimal.ONE))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("asset to sell");
        assertThatThrownBy(() -> service.buy("mallory", "BTC", BigDecimal.ONE))
                .isInstanceOf(PortfolioException.class).hasMessageContaining("Unknown user");
        verify(holdings, never()).save(any());
        verify(holdings, never()).saveAndFlush(any());
    }
}
