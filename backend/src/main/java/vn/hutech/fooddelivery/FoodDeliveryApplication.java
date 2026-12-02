package vn.hutech.fooddelivery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import java.util.TimeZone;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FoodDeliveryApplication {

    /** Gio Viet Nam: khop serverTimezone trong DB_URL va TZ cua MySQL trong docker-compose.yml. */
    static final String APP_TIME_ZONE = "Asia/Ho_Chi_Minh";

    public static void main(String[] args) {
        // Code dung LocalDateTime.now() va Timestamp.valueOf(LocalDateTime) theo mui gio mac dinh cua JVM.
        // May nhom (Windows gio VN) khong sao, nhung chay tren may/server dat UTC thi gio ghi xuong DB lech
        // 7 tieng: bao cao doanh thu theo ngay ra 0, loi moi tai xe het han sai gio. Chot gio VN cho ca app.
        TimeZone.setDefault(TimeZone.getTimeZone(APP_TIME_ZONE));
        SpringApplication.run(FoodDeliveryApplication.class, args);
    }
}
