package com.travel.config;

import java.sql.SQLException;
import java.util.stream.Stream;

import org.flywaydb.core.api.Location;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Resolve the original V27 only on development databases that already ran it.
 */
@Configuration(proxyBeanMethods = false)
@Profile("dev")
public class LegacyPlacePhotoFlywayConfiguration implements FlywayConfigurationCustomizer {
    @Override
    public void customize(FluentConfiguration configuration) {
        String history = configuration.getTable();
        try (var connection = configuration.getDataSource().getConnection()) {
            String schema = configuration.getDefaultSchema();
            if (schema == null && configuration.getSchemas().length > 0) schema = configuration.getSchemas()[0];
            if (schema == null) schema = connection.getSchema();
            String table = quote(schema) + "." + quote(history);

            try (var statement = connection.prepareStatement("SELECT to_regclass(?)")) {
                statement.setString(1, table);
                try (var rows = statement.executeQuery()) {
                    if (!rows.next() || rows.getString(1) == null) return;
                }
            }

            try (var statement = connection.prepareStatement(
                "SELECT 1 FROM " + table + " WHERE version=? AND script=? AND checksum=? AND success"
            )) {
                statement.setString(1, "27");
                statement.setString(2, "V27__limit_place_sample_photo_to_one.sql");
                statement.setInt(3, 1794389382);
                try (var rows = statement.executeQuery()) {
                    if (!rows.next()) return;
                }
            }

            configuration.locations(Stream.concat(
                Stream.of(configuration.getLocations()),
                Stream.of(new Location("classpath:db/legacy-place-photos"))
                ).toArray(Location[]::new));
        } catch (SQLException error) {
            throw new IllegalStateException("Could not read the development Flyway history", error);
        }
    }

    private static String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
