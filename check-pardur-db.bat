@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0" || exit /b 1
set "JAVA_TOOL_OPTIONS="
set "JDK_JAVA_OPTIONS="
set "_JAVA_OPTIONS="
set "CLASSPATH="
echo Pardur - JDBC-Pruefung mit separater Verbindung, nur SELECT
echo Kein App-Start, kein Flyway, keine Freigabe fuer ein Update.
powershell.exe -NoProfile -NonInteractive -Command "$ErrorActionPreference='Stop'; $d=Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString()); $rc=1; try { [void][IO.Directory]::CreateDirectory($d); $src=Join-Path $d 'Check.java'; $text=[IO.File]::ReadAllText((Join-Path $pwd 'check-pardur-db.bat')); [IO.File]::WriteAllText($src,$text.Substring($text.LastIndexOf('import java.io.*;'))); & java.exe $src; $rc=$LASTEXITCODE } catch { Write-Host 'Pruefung fehlgeschlagen. JDK 21 und TEMP-Verzeichnis pruefen.' } finally { if(Test-Path -LiteralPath $d){Remove-Item -LiteralPath $d -Recurse -Force} }; exit $rc"
set "rc=%errorlevel%"
if "%rc%"=="1" echo Keine vollstaendige Pruefung. JDK 21 und Konfiguration pruefen.
if /i not "%~1"=="--no-pause" pause
exit /b %rc%

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

class Check {
    static String step = "Vorhandene JAR unter backend/target pruefen";
    static boolean mismatch;

    static void check(String label, String actual, String expected) {
        boolean ok = expected.equals(actual);
        mismatch |= !ok;
        System.out.println((ok ? "[OK] " : "[ABWEICHUNG] ") + label + ": " + actual);
    }

    static Properties config() throws IOException {
        step = "DB_* in start-pardur.bat oder Umgebung pruefen";
        Properties p = new Properties();
        Path bat = Path.of("start-pardur.bat");
        if (Files.exists(bat)) {
            Pattern set = Pattern.compile("(?i)^\\s*@?set\\s+(\"?)(DB_HOST|DB_PORT|DB_NAME|DB_USER|DB_PASSWORD)=(.*)$");
            for (String line : Files.readAllLines(bat)) {
                if (line.matches("(?i).*(spring[._]datasource|spring[._]application[._]json).*"))
                    throw new IOException();
                Matcher m = set.matcher(line);
                if (!m.matches()) continue;
                String value = m.group(3);
                if (!m.group(1).isEmpty()) {
                    if (!value.endsWith("\"")) throw new IOException();
                    value = value.substring(0,value.length()-1);
                } else if (value.matches(".*[&|<>^].*")) throw new IOException();
                if (value.contains("%") || value.contains("\"")) throw new IOException();
                if (p.put(m.group(2).toUpperCase(Locale.ROOT),value)!=null) throw new IOException();
            }
        }
        for (String key : List.of("DB_HOST","DB_PORT","DB_NAME","DB_USER","DB_PASSWORD")) {
            if (!p.containsKey(key)) p.setProperty(key,Objects.requireNonNull(System.getenv(key)));
            if (p.getProperty(key).isBlank()) throw new IOException();
        }
        if (System.getenv().keySet().stream().anyMatch(k -> k.startsWith("SPRING_DATASOURCE_") ||
                k.equals("SPRING_APPLICATION_JSON"))) throw new IOException();
        if (!Set.of("localhost","127.0.0.1").contains(p.getProperty("DB_HOST")) ||
            !p.getProperty("DB_PORT").matches("[0-9]{1,5}") ||
            !p.getProperty("DB_NAME").matches("[A-Za-z0-9_]+")) throw new IOException();
        return p;
    }

    static void run() throws Exception {
        Path driver = Path.of(System.getProperty("jdk.launcher.sourcefile")).resolveSibling("connector.jar");
        try (ZipFile jar = new ZipFile("backend/target/pardur-app-0.0.1-SNAPSHOT.jar")) {
            var entry = jar.stream().filter(e -> e.getName().matches("BOOT-INF/lib/mysql-connector-j-[0-9.]+\\.jar"))
                    .findFirst().orElseThrow();
            try (var in = jar.getInputStream(entry)) { Files.copy(in,driver); }
            step = "JDBC-Konfiguration in der JAR weicht vom Projektstandard ab";
            try (var in = jar.getInputStream(jar.getEntry("BOOT-INF/classes/application.yml"))) {
                String config = new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                if (!config.lines().anyMatch(l -> l.strip().equals("url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:item_management}?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true")))
                    throw new IOException();
            }
        }
        Properties db = config();
        String url = "jdbc:mysql://" + db.getProperty("DB_HOST") + ":" + db.getProperty("DB_PORT") +
                "/" + db.getProperty("DB_NAME") + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&connectTimeout=5000&socketTimeout=10000";
        Properties credentials = new Properties();
        credentials.setProperty("user",db.getProperty("DB_USER"));
        credentials.setProperty("password",db.getProperty("DB_PASSWORD"));
        step = "JDBC-Verbindung fehlgeschlagen. Dienst, Port und Zugang pruefen";
        try (var loader = new URLClassLoader(new URL[]{driver.toUri().toURL()})) {
            Driver jdbc = (Driver)loader.loadClass("com.mysql.cj.jdbc.Driver").getConstructor().newInstance();
            try (Connection c = jdbc.connect(url,credentials); Statement st = c.createStatement()) {
                step = "Serverwerte nicht lesbar";
                System.out.println("Treiber: " + c.getMetaData().getDriverVersion());
                String mode = "NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_AUTO_CREATE_USER";
                try (ResultSet r = st.executeQuery("SELECT VERSION(),@@GLOBAL.sql_mode,@@SESSION.sql_mode," +
                        "@@GLOBAL.explicit_defaults_for_timestamp,@@character_set_server,@@collation_server,DATABASE()")) {
                    if (!r.next()) throw new SQLException();
                    check("Datenbank",r.getString(7),"item_management");
                    check("MariaDB",r.getString(1),"10.5.8-MariaDB");
                    check("SQL global",r.getString(2),mode);
                    check("SQL JDBC",r.getString(3),"STRICT_TRANS_TABLES,"+mode);
                    check("Timestamp-Defaults",r.getString(4),"0");
                    check("Zeichensatz",r.getString(5),"utf8");
                    check("Kollation",r.getString(6),"utf8_general_ci");
                }
                step = "Flyway-Historie nicht lesbar";
                try (ResultSet r = st.executeQuery("SELECT version, success FROM flyway_schema_history ORDER BY installed_rank")) {
                    int next = 0;
                    boolean baseline = true;
                    while (r.next()) {
                        if (next == 0 && "1".equals(r.getString(1))) { baseline = false; next++; }
                        if (!r.getBoolean(2) || !Integer.toString(next).equals(r.getString(1))) {
                            step = "Flyway-Historie lueckenhaft oder fehlerhaft";
                            throw new SQLException();
                        }
                        next++;
                    }
                    check("Flyway", "V"+(next-1),"V31");
                    check("Baseline 0", baseline ? "ja" : "nein", "ja");
                }
            }
        }
    }

    public static void main(String[] args) {
        try {
            run();
            System.out.println(mismatch ? "Abweichung vom V31-Vergleichsstand. Bitte pruefen." : "Alle Vergleichswerte stimmen.");
            System.exit(mismatch ? 2 : 0);
        } catch (Exception | LinkageError e) {
            System.out.println("[FEHLER] " + step);
            System.exit(1);
        }
    }
}
