package com.cryptolabs.feed.portfolio;

import com.cryptolabs.feed.config.CryptoFeedProperties;
import com.cryptolabs.feed.user.User;
import com.cryptolabs.feed.user.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.SortedSet;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A user's crypto holdings. Every method takes the signed-in username, so one user can never
 * read or change another user's portfolio.
 */
@Service
public class PortfolioService {

    /** Holdings are valued against this quote asset. */
    public static final String QUOTE = "USDT";
    static final BigDecimal MAX_QUANTITY = new BigDecimal("1e20");

    private final HoldingRepository holdings;
    private final UserRepository users;
    private final SortedSet<String> assets = new TreeSet<>();

    public PortfolioService(HoldingRepository holdings, UserRepository users, CryptoFeedProperties props) {
        this.holdings = holdings;
        this.users = users;
        for (String symbol : props.symbols()) {
            if (symbol.endsWith(QUOTE) && symbol.length() > QUOTE.length()) {
                assets.add(symbol.substring(0, symbol.length() - QUOTE.length()));
            }
        }
    }

    /** Assets that can be held: the bases of all tracked USDT pairs, so each one has a live price. */
    public SortedSet<String> tradableAssets() {
        return assets;
    }

    @Transactional(readOnly = true)
    public List<Holding> holdings(String username) {
        return holdings.findByUserIdOrderByAsset(userId(username));
    }

    /** Sets how much of {@code asset} the user owns, adding the holding if it is new. */
    @Transactional
    public Holding setQuantity(String username, String asset, BigDecimal quantity) {
        String code = asset == null ? "" : asset.trim().toUpperCase(Locale.ROOT);
        if (!assets.contains(code)) {
            throw new PortfolioException("Choose one of the tracked assets");
        }
        if (quantity == null || quantity.signum() <= 0) {
            throw new PortfolioException("Quantity must be greater than 0");
        }
        if (quantity.compareTo(MAX_QUANTITY) >= 0 || quantity.stripTrailingZeros().scale() > 18) {
            throw new PortfolioException("Quantity is too large or has more than 18 decimals");
        }
        Long userId = userId(username);
        Holding holding = holdings.findByUserIdAndAsset(userId, code)
                .orElseGet(() -> new Holding(userId, code, quantity));
        holding.setQuantity(quantity);
        return holdings.save(holding);
    }

    @Transactional
    public void remove(String username, String asset) {
        holdings.deleteByUserIdAndAsset(userId(username), asset);
    }

    private Long userId(String username) {
        return users.findByUsernameIgnoreCase(username).map(User::getId)
                .orElseThrow(() -> new PortfolioException("Unknown user"));
    }

    public static class PortfolioException extends RuntimeException {
        public PortfolioException(String message) {
            super(message);
        }
    }
}
