package com.example.cardpayment;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * 本番の compose（compose.prod.yaml）のアプリのログの設定（007 contracts/prod-compose-app.md、research.md R2〜R5）。
 *
 * <p>リポジトリのルート（pom.xml のある場所）の compose.prod.yaml と .env.example を読む。ルートは、今の場所から上に向かって探すので、 IDE
 * などでルート以外の場所から動かしても読める。
 */
class ProdComposeLoggingTests {

    @Test
    void appのログはawslogsで送る() {
        assertThat(logging("app")).containsEntry("driver", "awslogs");
    }

    @Test
    void appのログの送り先はアプリのロググループ() {
        assertThat(loggingOptions()).containsEntry("awslogs-group", "/card-payment-simulator/app");
    }

    @Test
    void appのログのリージョンは直接書かずに環境変数から読み無いときは止める() {
        assertThat(loggingOptions().get("awslogs-region"))
                .asString()
                .startsWith("${AWS_LOGS_REGION:?");
    }

    @Test
    void AWSに送れなくてもアプリが起動するようにnonBlockingで送る() {
        assertThat(loggingOptions()).containsEntry("mode", "non-blocking");
    }

    @Test
    void 送れないあいだにためるログは4MBまで() {
        assertThat(loggingOptions()).containsEntry("max-buffer-size", "4m");
    }

    @Test
    void ロググループをDockerに作らせない() {
        assertThat(loggingOptions()).doesNotContainKey("awslogs-create-group");
    }

    @Test
    void DBのログは送らない() {
        assertThat(service("db")).doesNotContainKey("logging");
    }

    @Test
    void 本番だけログを1行1件のJSONにする() {
        assertThat(environment()).containsEntry("LOGGING_STRUCTURED_FORMAT_CONSOLE", "logstash");
    }

    @Test
    void 本番だけ起動のときにDBを最大60秒待つ() {
        assertThat(environment().get("SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT"))
                .hasToString("60000");
    }

    @Test
    void envExampleにログのリージョンの項目がある() throws IOException {
        assertThat(Files.readAllLines(repositoryRoot().resolve(".env.example")))
                .anyMatch(line -> line.startsWith("AWS_LOGS_REGION="));
    }

    private static Map<String, Object> loggingOptions() {
        return map(logging("app").get("options"), "app の logging.options");
    }

    private static Map<String, Object> logging(String name) {
        return map(service(name).get("logging"), name + " の logging");
    }

    private static Map<String, Object> environment() {
        return map(service("app").get("environment"), "app の environment");
    }

    private static Map<String, Object> service(String name) {
        Map<String, Object> services = map(compose().get("services"), "services");
        return map(services.get(name), "services." + name);
    }

    private static Map<String, Object> compose() {
        try {
            return new Yaml().load(Files.readString(repositoryRoot().resolve("compose.prod.yaml")));
        } catch (IOException e) {
            throw new IllegalStateException("compose.prod.yaml を読めない", e);
        }
    }

    /** 今の場所から上に向かって、pom.xml のある場所を探す。 */
    private static Path repositoryRoot() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            if (Files.exists(dir.resolve("pom.xml"))) {
                return dir;
            }
        }
        throw new IllegalStateException("pom.xml のある場所が見つからない: " + Path.of("").toAbsolutePath());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value, String what) {
        assertThat(value).as(what).isInstanceOf(Map.class);
        return (Map<String, Object>) value;
    }
}
