package com.maintainflow.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.maintainflow.user.Role;
import com.maintainflow.user.Specialty;
import com.maintainflow.user.User;
import com.maintainflow.user.UserRepository;

/**
 * Loads demo users when the users table is empty (SRS Section 9, F-31):
 * 2 supervisors, 6 technicians (3 mechanical, 3 electrical) and 30 operators.
 * Turn it off with APP_SEED_ENABLED=false. Equipment demo data is added by the equipment module.
 */
@Component
@Order(1)
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    /** Shared password of all demo accounts; documented in the README. */
    public static final String DEMO_PASSWORD = "Demo1234";

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final List<String> OPERATOR_NAMES = List.of(
            "Ahmet Yılmaz", "Mehmet Kaya", "Mustafa Demir", "Ali Şahin", "Hüseyin Çelik",
            "Hasan Yıldız", "İbrahim Yıldırım", "İsmail Öztürk", "Osman Aydın", "Yusuf Özdemir",
            "Murat Arslan", "Ömer Doğan", "Ramazan Kılıç", "Halil Aslan", "Süleyman Çetin",
            "Abdullah Kara", "Mahmut Koç", "Recep Kurt", "Salih Özkan", "Kemal Şimşek",
            "Ayşe Polat", "Fatma Erdoğan", "Emine Güneş", "Hatice Aksoy", "Zeynep Tekin",
            "Elif Bulut", "Meryem Keskin", "Şerife Ünal", "Sultan Güler", "Hacer Karaca");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        // Hash once: all demo accounts share the same password.
        String hash = passwordEncoder.encode(DEMO_PASSWORD);

        userRepository.save(new User("supervisor1", hash, "Serkan Uçar", Role.SUPERVISOR, null));
        userRepository.save(new User("supervisor2", hash, "Derya Tunç", Role.SUPERVISOR, null));

        userRepository.save(new User("tech1", hash, "Cem Yavuz", Role.TECHNICIAN, Specialty.MECHANICAL));
        userRepository.save(new User("tech2", hash, "Burak Eren", Role.TECHNICIAN, Specialty.MECHANICAL));
        userRepository.save(new User("tech3", hash, "Volkan Sarı", Role.TECHNICIAN, Specialty.MECHANICAL));
        userRepository.save(new User("tech4", hash, "Gökhan Ateş", Role.TECHNICIAN, Specialty.ELECTRICAL));
        userRepository.save(new User("tech5", hash, "Selin Kaplan", Role.TECHNICIAN, Specialty.ELECTRICAL));
        userRepository.save(new User("tech6", hash, "Tolga Işık", Role.TECHNICIAN, Specialty.ELECTRICAL));

        for (int i = 0; i < OPERATOR_NAMES.size(); i++) {
            userRepository.save(new User("operator" + (i + 1), hash, OPERATOR_NAMES.get(i), Role.OPERATOR, null));
        }
        log.info("Demo users created: {} accounts, password '{}'", userRepository.count(), DEMO_PASSWORD);
    }
}
