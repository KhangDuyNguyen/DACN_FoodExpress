package vn.hutech.fooddelivery.tracking;

import org.springframework.core.InfrastructureProxy;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.hutech.fooddelivery.notification.NotificationRealtimeChannel;
import vn.hutech.fooddelivery.security.AuthUser;
import vn.hutech.fooddelivery.security.JwtService;
import vn.hutech.fooddelivery.user.UserRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class StompAuthorizationSessions {
    static final int MAX_SESSIONS = 2048;
    static final int MAX_SUBSCRIPTIONS = 64;
    // Budget for one permission read, also when the database stops answering.
    static final int PERMISSION_TIMEOUT_SECONDS = 2;
    // A silent database is only noticed by the socket read timeout: the transaction timeout limits statements,
    // not the read-only and isolation round trips made while the transaction begins. On TLS a timed-out read
    // costs that timeout twice (the driver closes the socket, and the TLS close waits as long again for the
    // peer), so half the budget keeps a stalled check within it.
    static final int PERMISSION_NETWORK_TIMEOUT_MS = PERMISSION_TIMEOUT_SECONDS * 1000 / 2;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<Session> rotation = new ConcurrentLinkedQueue<>();
    private final JwtService jwt;
    private final UserRepository users;
    private final OrderTrackingSubscriptionAuthorization tracking;
    private final MerchantOrderSubscriptionAuthorization merchant;
    private final TransactionTemplate permissionRead;

    public StompAuthorizationSessions(JwtService jwt, UserRepository users,
            OrderTrackingSubscriptionAuthorization tracking, MerchantOrderSubscriptionAuthorization merchant,
            PlatformTransactionManager transactions) {
        this.jwt = jwt;
        this.users = users;
        this.tracking = tracking;
        this.merchant = merchant;
        permissionRead = new TransactionTemplate(boundNetworkWait(transactions));
        permissionRead.setReadOnly(true);
        permissionRead.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        permissionRead.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        permissionRead.setTimeout(PERMISSION_TIMEOUT_SECONDS);
    }

    // The bound must be on the connection before the transaction begins, so permission reads get their own
    // transaction manager over the same pool, through a DataSource that sets it on every borrowed connection.
    private static PlatformTransactionManager boundNetworkWait(PlatformTransactionManager transactions) {
        if (transactions instanceof DataSourceTransactionManager jdbc && jdbc.getDataSource() != null) {
            return new DataSourceTransactionManager(new PermissionDataSource(jdbc.getDataSource()));
        }
        return transactions;
    }

    // Hikari restores the pool's own network timeout when the connection is returned. As an InfrastructureProxy
    // this DataSource shares the target's transaction key, so the repositories called during a check (which use
    // the target directly) keep joining the check's transaction.
    static final class PermissionDataSource extends DelegatingDataSource implements InfrastructureProxy {
        PermissionDataSource(DataSource target) { super(target); }

        @Override
        public Connection getConnection() throws SQLException {
            Connection connection = obtainTargetDataSource().getConnection();
            try {
                int current = connection.getNetworkTimeout();
                if (current == 0 || current > PERMISSION_NETWORK_TIMEOUT_MS) {
                    connection.setNetworkTimeout(Runnable::run, PERMISSION_NETWORK_TIMEOUT_MS);
                }
                return connection;
            } catch (SQLException | RuntimeException exception) {
                try { connection.close(); } catch (SQLException suppressed) { exception.addSuppressed(suppressed); }
                throw exception;
            }
        }

        @Override
        public Object getWrappedObject() { return obtainTargetDataSource(); }
    }

    synchronized void connected(String id, String bearer, Authentication authentication) {
        if (id == null || bearer == null || sessions.size() >= MAX_SESSIONS || sessions.containsKey(id)) {
            throw new org.springframework.security.access.AccessDeniedException("WebSocket session unavailable");
        }
        Session state = new Session(id, bearer, authentication);
        sessions.put(id, state);
        rotation.add(state);
    }

    Subscription subscribe(String id, String subscription, String destination) {
        Session state = sessions.get(id);
        if (state == null || subscription == null || subscription.length() > 128 || destination == null
                || destination.length() > 256 || !authorized(state, destination)) return null;
        synchronized (state) {
            if (state.revoked.get() || state.destinations.size() >= MAX_SUBSCRIPTIONS) return null;
            Subscription registration = new Subscription(state, subscription, destination);
            return state.destinations.putIfAbsent(subscription, registration) == null ? registration : null;
        }
    }

    boolean authorized(Session state, String destination) {
        if (state.revoked.get()) return false;
        try {
            return Boolean.TRUE.equals(permissionRead.execute(status -> {
                AuthUser token = jwt.parse(state.bearer);
                AuthUser identity = (AuthUser) state.authentication.getPrincipal();
                var account = users.findById(identity.id());
                if (token.id() != identity.id() || account.isEmpty() || account.get().isBlocked()
                        || !identity.role().equals(account.get().role())) return false;
                if (destination == null) return true;
                return tracking.canSubscribe(state.authentication, destination)
                        || merchant.canSubscribe(state.authentication, destination)
                        || (NotificationRealtimeChannel.SUBSCRIPTION.equals(destination)
                            && NotificationRealtimeChannel.supportsRole(identity.role()));
            })) && !state.revoked.get();
        } catch (RuntimeException exception) {
            // Missing permission data and unavailable storage both deny delivery.
            return false;
        }
    }

    Session get(String id) { return id == null ? null : sessions.get(id); }
    void unsubscribe(String id, String subscription) {
        Session state = get(id);
        if (state != null && subscription != null) state.destinations.remove(subscription);
    }
    synchronized void disconnected(String id) {
        disconnected(get(id));
    }
    synchronized void disconnected(Session state) {
        if (state != null && sessions.remove(state.id, state)) {
            state.revoked.set(true);
            state.destinations.clear();
            rotation.remove(state);
        }
    }
    void rollback(Subscription registration) {
        if (registration != null && sessions.get(registration.session.id) == registration.session) {
            registration.session.destinations.remove(registration.id, registration);
        }
    }

    static final class Subscription {
        final Session session;
        final String id;
        final String destination;
        Subscription(Session session, String id, String destination) {
            this.session = session;
            this.id = id;
            this.destination = destination;
        }
    }

    Session next() { return rotation.poll(); }
    void rotate(Session state) { if (sessions.get(state.id) == state) rotation.add(state); }
    public int size() { return sessions.size(); }
    public int subscriptionCount() { return sessions.values().stream().mapToInt(s -> s.destinations.size()).sum(); }

    static boolean protectedDestination(String destination) {
        return destination != null && (destination.startsWith("/topic/orders/")
                || destination.startsWith("/topic/restaurants/") || destination.startsWith("/queue/notifications")
                || destination.startsWith("/user/queue/notifications"));
    }

    static final class Session {
        final String id;
        final String bearer;
        final Authentication authentication;
        final Map<String, Subscription> destinations = new ConcurrentHashMap<>();
        final AtomicBoolean revoked = new AtomicBoolean();
        final AtomicBoolean closing = new AtomicBoolean();
        Session(String id, String bearer, Authentication authentication) {
            this.id = id;
            this.bearer = bearer;
            this.authentication = authentication;
        }
    }
}
