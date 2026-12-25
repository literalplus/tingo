package li.l1t.tingo;

import li.l1t.tingo.config.TingoProperties;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import static org.junit.jupiter.api.Assertions.assertTrue;

class LandingControllerTest {
    @Test
    void rendersSecureCookieSettingForBothModes() {
        TingoProperties properties = new TingoProperties();
        LandingController controller = new LandingController();
        ReflectionTestUtils.setField(controller, "configuration", properties);

        assertTrue(render(controller).contains("data-secure-auth-cookie=\"true\""));
        properties.setSecureAuthCookie(false);
        assertTrue(render(controller).contains("data-secure-auth-cookie=\"false\""));
    }

    private String render(LandingController controller) {
        ExtendedModelMap model = new ExtendedModelMap();
        String view = controller.main(model);
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine.process(view, new Context(null, model));
    }
}
