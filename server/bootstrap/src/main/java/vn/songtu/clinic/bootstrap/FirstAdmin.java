package vn.songtu.clinic.bootstrap;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import vn.songtu.clinic.application.identity.in.AccountUseCases;

/** TK-05: có ADMIN_EMAIL thì tạo chủ phòng khám đầu tiên, chỉ khi chưa có ai. */
@Component
class FirstAdmin implements ApplicationRunner {

    private final AccountUseCases accounts;
    private final ClinicProperties properties;

    FirstAdmin(AccountUseCases accounts, ClinicProperties properties) {
        this.accounts = accounts;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        ClinicProperties.Admin a = properties.admin();
        if (a != null && a.email() != null && !a.email().isBlank()) accounts.ensureFirstAdmin(a.email(), a.password(), a.name());
    }
}
