package com.cryptolabs.feed.portfolio;

import com.cryptolabs.feed.config.CryptoFeedProperties;
import com.cryptolabs.feed.user.User;
import com.cryptolabs.feed.user.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;
import org.springframework.dao.DataIntegrityViolationException;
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

    /** Adds {@code quantity} of {@code asset} to the user's holding, creating it if needed. */
    @Transactional
    public Holding buy(String username, String asset, BigDecimal quantity) {
        String code = assetCode(asset);
        if (!assets.contains(code)) {
            throw new PortfolioException("Choose one of the tracked assets");
        }
        checkQuantity(quantity);
        Long userId = userId(username);
        Optional<Holding> existing = holdings.findForUpdate(userId, code);
        if (existing.isEmpty()) {
            try {
                // flush now so a concurrent first buy of the same asset fails here, not at commit
                return holdings.saveAndFlush(new Holding(userId, code, quantity));
            } catch (DataIntegrityViolationException e) {
                throw new PortfolioException("Your portfolio changed at the same time. Please try again.");
            }
        }
        Holding holding = existing.get();
        BigDecimal total = holding.getQuantity().add(quantity);
        if (total.compareTo(MAX_QUANTITY) >= 0) {
            throw new PortfolioException("Quantity is too large");
        }
        holding.setQuantity(total);
        return holdings.save(holding);
    }

    /**
     * Removes {@code quantity} of {@code asset} from the user's holding. Selling everything
     * deletes the holding.
     *
     * @return the remaining quantity (zero if the holding was sold out)
     */
    @Transactional
    public BigDecimal sell(String username, String asset, BigDecimal quantity) {
        String code = assetCode(asset);
        if (code.isEmpty()) {
            throw new PortfolioException("Choose the asset to sell");
        }
        checkQuantity(quantity);
        Holding holding = holdings.findForUpdate(userId(username), code)
                .orElseThrow(() -> new PortfolioException("You don't hold any " + code));
        BigDecimal remaining = holding.getQuantity().subtract(quantity);
        if (remaining.signum() < 0) {
            throw new PortfolioException("You only hold " + holding.getQuantity().stripTrailingZeros().toPlainString()
                    + " " + code);
        }
        if (remaining.signum() == 0) {
            holdings.delete(holding);
        } else {
            holding.setQuantity(remaining);
            holdings.save(holding);
        }
        return remaining;
    }

    private static String assetCode(String asset) {
        return asset == null ? "" : asset.trim().toUpperCase(Locale.ROOT);
    }

    private static void checkQuantity(BigDecimal quantity) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new PortfolioException("Quantity must be greater than 0");
        }
        if (quantity.compareTo(MAX_QUANTITY) >= 0 || quantity.stripTrailingZeros().scale() > 18) {
            throw new PortfolioException("Quantity is too large or has more than 18 decimals");
        }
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
