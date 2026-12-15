import com.fasterxml.jackson.databind.*;
import org.flywaydb.core.Flyway;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** Local fixture only. No remote URL, no production credentials and no account exports. */
class Catalog {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Connection db;

    Catalog(Connection connection) { db = connection; }

    static void require(boolean ok, String message) {
        if (!ok) {
            System.out.println("Goal3 STOP: " + message);
            throw new IllegalStateException(message);
        }
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        Path privateDir = Path.of(args[3]);
        String port = args[5];
        var fixtures = Map.of("13327", "catalog.cp1.json", "13328", "catalog.cp2.json", "13329", "catalog.json");
        require(Path.of(args[4]).getFileName().toString().equals(fixtures.get(port)), "Unexpected local fixture port");
        int expectedMigrations = port.equals("13329") ? 16 : 15;
        String url = "jdbc:mysql://127.0.0.1:" + port +
                "/fooddelivery?sslMode=DISABLED&allowPublicKeyRetrieval=true&connectionTimeZone=Asia/Ho_Chi_Minh";
        var props = new Properties();
        try (var f = Files.newInputStream(privateDir.resolve("db.env"))) { props.load(f); }
        String user = "goal3app";
        String pass = props.getProperty("MYSQL_PASSWORD");
        try (Connection connection = DriverManager.getConnection(url, user, pass)) {
            Catalog catalog = new Catalog(connection);
            require(catalog.number("SELECT @@hostname=? AND database()='fooddelivery' AND @@session.time_zone='+07:00'", args[1]) == 1,
                    "Dedicated hostname, DB or time zone does not match");
            Flyway flyway = Flyway.configure().dataSource(url, user, pass)
                    .locations("filesystem:" + args[2]).cleanDisabled(true).load();
            require(Set.of("init","plan","apply","verify").contains(mode),"Unsupported action");
            if (mode.equals("init")) {
                require(catalog.number("SELECT count(*) FROM information_schema.tables WHERE table_schema=database()") == 0,
                        "Migrate empty schema only");
                flyway.migrate();
            }
            flyway.validate();
            require(catalog.number("SELECT count(*) FROM flyway_schema_history WHERE success=1") == expectedMigrations,
                    "Unexpected migration count");
            System.out.printf("Goal3 Flyway %d/%d checksums validated%n", expectedMigrations, expectedMigrations);
            System.out.printf("Goal3 users=%d restaurants=%d menu_items=%d combos=%d orders=%d%n",
                    catalog.count("users"), catalog.count("restaurants"), catalog.count("menu_items"),
                    catalog.count("combos"), catalog.count("orders"));
            if (mode.equals("init")) return;
            catalog.stage(mode, JSON.readTree(Path.of(args[4]).toFile()), privateDir);
        }
    }

    int count(String table) throws SQLException { return number("SELECT COUNT(*) FROM " + table); }

    private PreparedStatement prepare(String sql, Object... values) throws SQLException {
        var stmt = db.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        for (int i = 0; i < values.length; i++) stmt.setObject(i+1, values[i]);
        return stmt;
    }

    int number(String sql, Object... values) throws SQLException {
        try (var stmt = prepare(sql, values); var rows = stmt.executeQuery()) {
            require(rows.next(), "Missing expected DB row");
            int value = rows.getInt(1);
            require(!rows.wasNull() && !rows.next(), "Ambiguous DB mapping");
            return value;
        }
    }

    int insert(String sql, Object... values) throws SQLException {
        try (var stmt = prepare(sql, values)) {
            require(stmt.executeUpdate() == 1, "Expected one inserted record");
            try (var rows = stmt.getGeneratedKeys()) {
                require(rows.next(), "Missing generated ID");
                return rows.getInt(1);
            }
        }
    }

    private static JsonNode loadAccounts(Path privateDir, JsonNode stores) throws IOException {
        Path path = privateDir.resolve("accounts.private.json");
        if (!Files.exists(path)) {
            var accounts = JSON.createObjectNode();
            addAccount(accounts, "admin", 91, "ADMIN", "Quản trị thử nghiệm");
            addAccount(accounts, "customer", 21, "CUSTOMER", "Khách thử nghiệm");
            for (int i=1;i<=3;i++) addAccount(accounts, "driver0"+i, 30+i, "DRIVER", "Tài xế thử nghiệm "+i);
            int phone = 11;
            for (var store : stores) {
                addAccount(accounts, store.path("slug").asText(), phone++, "MERCHANT", store.path("name").asText());
            }
            Files.write(path, JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(accounts), StandardOpenOption.CREATE_NEW);
        }
        JsonNode accounts = JSON.readTree(path.toFile());
        require(accounts.size() == 14, "Expected 14 isolated demo accounts");
        return accounts;
    }

    private static void addAccount(com.fasterxml.jackson.databind.node.ObjectNode users, String slug,
                                   int phone, String role, String name) {
        byte[] random = new byte[16];
        new java.security.SecureRandom().nextBytes(random);
        users.putObject(slug).put("phone", String.format(Locale.ROOT,"09000000%02d",phone))
                .put("email", (role.equals("MERCHANT") ? "merchant."+slug : slug+".demo")+"@example.com")
                .put("name", name).put("role",role).put("password", Base64.getUrlEncoder().withoutPadding().encodeToString(random));
    }

    void addUsers(JsonNode accounts) throws SQLException {
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
        for (var a: accounts) {
            String role = a.path("role").asText();
            int id = insert("INSERT INTO users(full_name,phone,email,role,password_hash) VALUES(?,?,?,?,?)",
                    a.path("name").asText(),a.path("phone").asText(),a.path("email").asText(),role,
                    bcrypt.encode(a.path("password").asText()));
            if ("DRIVER".equals(role)) {
                insert("INSERT INTO drivers(user_id,status,is_online) VALUES(?,'APPROVED',0)", id);
            }
        }
    }

    private void addStore(JsonNode store, JsonNode user, int slot) throws SQLException {
        String name = store.path("name").asText();
        String phone = user.path("phone").asText();
        int owner = number("SELECT id FROM users WHERE phone=? AND role='MERCHANT'", phone);
        int merchant = insert("INSERT INTO merchants(owner_user_id,business_name,contact_phone,status) VALUES(?,?,?,'APPROVED')",
                owner, name, phone);
        int restaurant = insert("""
                INSERT INTO restaurants(merchant_id,name,phone,address,lat,lng,logo_url,cover_url,open_status,status)
                VALUES(?,?,?,?,?,?,?,?,'OPEN','APPROVED')
                """, merchant,name,phone,"Điểm mô phỏng "+(slot+1)+", TP.HCM",10.800 + 0.002*(slot/3),
                106.714 + 0.002*(slot%3), store.path("logo").asText(),store.path("cover").asText());
        int cuisine = number("SELECT id FROM cuisines WHERE name=?",store.path("cuisine").asText());
        try (var link = prepare("INSERT INTO restaurant_cuisines(restaurant_id,cuisine_id) VALUES (?,?)", restaurant, cuisine)) {
            link.executeUpdate();
        }
        for (int day=1;day<=7;day++) {
            insert("INSERT INTO restaurant_hours(restaurant_id,day_of_week,open_time,close_time) VALUES (?,?,'00:00','23:59:59')",
                    restaurant,day);
        }
        Map<String,Integer> groups = new LinkedHashMap<>();
        Map<Integer,Integer> ids = new HashMap<>();
        int sort=0;
        for (var item:store.path("items")) {
            String groupName = item.path("group").asText("Thực đơn");
            if (!groups.containsKey(groupName)) {
                int groupId = insert("INSERT INTO menu_categories(restaurant_id,name,sort_order) VALUES (?,?,?)",
                        restaurant, groupName, groups.size());
                groups.put(groupName, groupId);
            }
            int category = groups.get(groupName);
            int id = insert("INSERT INTO menu_items(category_id,name,description,price,image_url,sort_order) VALUES(?,?,?,?,?,?)",
                    category,item.path("name").asText(),item.path("description").asText(),
                    item.path("price").asInt(),item.path("image").asText(),sort++);
            if (item.hasNonNull("referenceId")) ids.put(item.path("referenceId").asInt(), id);
            if ("Cơm thịt kho".equals(item.path("name").asText())) {
                int group = insert("INSERT INTO option_groups(menu_item_id,name,min_select,max_select) VALUES(?,?,0,2)",id,"Thêm phần");
                insert("INSERT INTO options(group_id,name,extra_price,sort_order) VALUES(?,?,5000,1)",group,"Thêm rau");
                insert("INSERT INTO options(group_id,name,extra_price,sort_order) VALUES(?,?,7000,2)",group,"Thêm trứng");
            }
        }
        for (var combo:store.path("combos")) {
            int id = insert("INSERT INTO combos(restaurant_id,name,description,price,image_url) VALUES(?,?,?,?,?)",
                    restaurant,combo.path("name").asText(),combo.path("description").asText(),combo.path("price").asInt(),
                    combo.path("image").asText());
            for(var c:combo.path("components")) {
                try (var link = prepare("INSERT INTO combo_items(combo_id,menu_item_id,quantity) VALUES(?,?,?)",
                        id,Objects.requireNonNull(ids.get(c.path("item").asInt())),c.path("quantity").asInt())) {
                    link.executeUpdate();
                }
            }
        }
    }

    void verify(JsonNode stores, JsonNode users, Path dir) throws Exception {
        require(number("SELECT COUNT(*) FROM restaurants WHERE status IN ('ACTIVE','APPROVED')") == 9,
                "9 visible restaurants");
        require(number("SELECT COUNT(*) FROM restaurants WHERE id BETWEEN 1 AND 15 AND status='HIDDEN'") == 15,
                "15 local Flyway restaurants hidden");
        require(number("SELECT COUNT(*) FROM users WHERE id BETWEEN 1 AND 8 AND status='LOCKED'") == 8, "8 seed users locked");
        int merchants=0;
        var mapping = JSON.createArrayNode();
        for(var user: users) {
            int userId = number("SELECT id FROM users WHERE email=? AND phone=? AND role=? AND status='ACTIVE'",
                    user.path("email").asText(),user.path("phone").asText(),user.path("role").asText());
            if ("DRIVER".equals(user.path("role").asText())) {
                require(number("SELECT COUNT(*) FROM drivers WHERE user_id=? AND status='APPROVED'",userId)==1, "Approved driver");
            }
        }
        for (var store: stores) {
            var user = users.path(store.path("slug").asText());
            int merchant = number("""
                    SELECT m.id FROM merchants m JOIN users u ON u.id=m.owner_user_id
                    WHERE u.email=? AND m.status='APPROVED'
                    """,user.path("email").asText());
            int restaurant = number("""
                    SELECT r.id FROM restaurants r JOIN restaurant_cuisines rc ON rc.restaurant_id=r.id
                    JOIN cuisines c ON rc.cuisine_id=c.id WHERE r.merchant_id=? AND r.name=? AND c.name=?
                    AND r.logo_url=? AND r.cover_url=? AND r.status='APPROVED' AND r.open_status='OPEN'
                    """, merchant,store.path("name").asText(),store.path("cuisine").asText(),
                    store.path("logo").asText(),store.path("cover").asText());
            var row = mapping.addObject().put("slug",store.path("slug").asText()).put("merchant",merchant).put("restaurant",restaurant);
            var items = row.putArray("items");
            var combos = row.putArray("combos");
            Map<Integer,Integer> ids = new HashMap<>();
            Map<String,Integer> groups = new LinkedHashMap<>();
            for (var item: store.path("items")) {
                String groupName = item.path("group").asText("Thực đơn");
                groups.putIfAbsent(groupName, groups.size());
                int id = number("""
                        SELECT i.id FROM menu_items i JOIN menu_categories c ON c.id=i.category_id
                        WHERE c.restaurant_id=? AND i.name=? AND i.description=? AND i.price=? AND i.image_url=?
                        AND i.is_available=1 AND c.is_active=1 AND c.name=? AND c.sort_order=?
                        """,restaurant,item.path("name").asText(),item.path("description").asText(),
                        item.path("price").asInt(),item.path("image").asText(),groupName,groups.get(groupName));
                items.addObject().put("localId",id).put("name",item.path("name").asText()).set("referenceId",item.get("referenceId"));
                if (item.hasNonNull("referenceId")) ids.put(item.path("referenceId").asInt(),id);
                if ("Cơm thịt kho".equals(item.path("name").asText())) {
                    require(number("""
                            SELECT COUNT(*) FROM option_groups g JOIN options o ON g.id=o.group_id
                            WHERE menu_item_id=? AND min_select=0 AND max_select=2 AND o.is_available=1
                            AND ((o.name='Thêm rau' AND extra_price=5000) OR (o.name='Thêm trứng' AND extra_price=7000))
                            """,id)==2, "Topping mapping");
                }
            }
            require(number("SELECT COUNT(*) FROM menu_categories WHERE restaurant_id=?", restaurant)==groups.size(),
                    "Unexpected menu group count");
            for (var c:store.path("combos")) {
                int combo = number("""
                        SELECT id FROM combos WHERE restaurant_id=? AND name=? AND price=? AND description=? AND image_url=? AND is_available=1
                        """,restaurant,c.path("name").asText(),c.path("price").asInt(),c.path("description").asText(),c.path("image").asText());
                combos.addObject().put("localId",combo).put("referenceId",c.path("referenceId").asInt());
                require(number("SELECT COUNT(*) FROM combo_items WHERE combo_id=?",combo)==c.path("components").size(),"Combo size");
                for (var component:c.path("components")) {
                    require(number("SELECT quantity FROM combo_items WHERE combo_id=? AND menu_item_id=?",
                            combo,ids.get(component.path("item").asInt()))==component.path("quantity").asInt(),"Combo contents");
                }
            }
            merchants++;
        }
        require(merchants==9 && count("menu_items")==202 && count("combos")==4, "Exact catalog size");
        var file=dir.resolve("catalog-map.local.json");
        if (Files.exists(file)) require(mapping.equals(JSON.readTree(file.toFile())), "Local ID mismatch");
        else Files.write(file, JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(mapping), StandardOpenOption.CREATE_NEW);
        System.out.println("Goal3 verified 9/66/4, owners, assets, options, 3 approved drivers and 14 accounts");
    }

    void stage(String mode, JsonNode stores, Path dir) throws Exception {
        require(stores.size()==9,"Invalid catalog");
        boolean fresh = count("restaurants")==15 && count("users")==8 && count("menu_items")==136
                && count("combos")==0 && count("orders")==0 && count("drivers")==0;
        if (fresh) {
            require(number("SELECT COUNT(*) FROM restaurants WHERE id BETWEEN 1 AND 15 AND status='APPROVED'")==15,
                    "Unexpected base restaurants");
            require(!mode.equals("verify"),"Empty local database");
            for (var store:stores) {
                require(number("SELECT COUNT(*) FROM restaurants WHERE name=?",store.path("name").asText())==0,
                        "Store would duplicate Flyway data");
                require(number("SELECT COUNT(*) FROM cuisines WHERE name=?",store.path("cuisine").asText())==1, "Cuisine unknown");
            }
        }
        if (mode.equals("plan")) {
            System.out.println(fresh ? "Goal3 plan: lock 8 fixture users, hide 15 seed restaurants, add 14 accounts, 9 stores/66 items/4 combos"
                    : "Goal3 plan: no changes, verify provisioned state");
            return;
        }
        require(fresh || Files.isRegularFile(dir.resolve("accounts.private.json")), "Expected private fixture mapping");
        var accounts = loadAccounts(dir, stores);
        if (fresh) {
            for (var a: accounts) {
                require(number("SELECT COUNT(*) FROM users WHERE email=? OR phone=?", a.path("email").asText(),
                        a.path("phone").asText())==0,"Demo identity already in use");
            }
            db.setAutoCommit(false);
            try {
                try (var stmt=db.createStatement()) {
                    require(stmt.executeUpdate("UPDATE users SET status='LOCKED' WHERE id BETWEEN 1 AND 8 AND status='ACTIVE'")==7,
                            "Expected 7 active Flyway accounts");
                    require(stmt.executeUpdate("UPDATE restaurants SET status='HIDDEN' WHERE id BETWEEN 1 AND 15 AND status='APPROVED'")==15,
                            "Expected 15 approved Flyway restaurants");
                }
                addUsers(accounts);
                int slot=0;
                for(var store:stores) addStore(store,accounts.path(store.path("slug").asText()),slot++);
                verify(stores,accounts,dir);
                db.commit();
                System.out.println("Goal3 committed to dedicated local database");
            } catch (Exception e) {
                db.rollback();
                throw e;
            }
        } else {
            verify(stores,accounts,dir);
            System.out.println("Goal3 no-op - no DB writes");
        }
    }
}
