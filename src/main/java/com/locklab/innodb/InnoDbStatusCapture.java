package com.locklab.innodb;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

@Slf4j
@Component
@RequiredArgsConstructor
public class InnoDbStatusCapture {

    private final DataSource dataSource;

    public String capture() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SHOW ENGINE INNODB STATUS")) {

            if (rs.next()) {
                String status = rs.getString("Status");
                log.info("=== InnoDB Status Captured ===");
                return status;
            }
        } catch (Exception e) {
            log.error("Failed to capture InnoDB status", e);
        }
        return "";
    }

    public String extractSection(String fullStatus, String sectionName) {
        String[] lines = fullStatus.split("\n");
        StringBuilder section = new StringBuilder();
        boolean capturing = false;

        for (String line : lines) {
            if (line.contains(sectionName)) {
                capturing = true;
            } else if (capturing && line.startsWith("---")) {
                break;
            }
            if (capturing) {
                section.append(line).append("\n");
            }
        }
        return section.toString();
    }
}
