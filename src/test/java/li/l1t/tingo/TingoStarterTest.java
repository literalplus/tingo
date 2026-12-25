package li.l1t.tingo;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.http.MockHttpOutputMessage;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TingoStarterTest {
    @Test
    void prefixesJsonResponsesWithTheAngularSecurityPrefix() throws Exception {
        HttpMessageConverters.ServerBuilder builder = HttpMessageConverters.forServer();
        builder.registerDefaults();
        new TingoStarter().jsonPrefixCustomizer().customize(builder);

        JacksonJsonHttpMessageConverter converter = null;
        for (var messageConverter : builder.build()) {
            if (messageConverter instanceof JacksonJsonHttpMessageConverter jacksonConverter) {
                converter = jacksonConverter;
                break;
            }
        }

        assertNotNull(converter);
        MockHttpOutputMessage output = new MockHttpOutputMessage();
        converter.write(Map.of("token", "test"), MediaType.APPLICATION_JSON, output);
        String body = new String(output.getBodyAsBytes(), StandardCharsets.UTF_8);

        assertTrue(body.startsWith(")]}',\n"), body);
    }
}
