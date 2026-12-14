package com.portfolio.alert.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs right before Hibernate `ddl-auto=update` initializes so pre-existing
 * MySQL/TiDB `alert_history` tables (e.g. legacy `updated_at NOT NULL` or
 * missing `message`/`is_cleared`) are safely upgraded without breaking inserts.
 */
@Component
public class AlertHistorySchemaRepair implements BeanPostProcessor {

    private static final Logger logger = LoggerFactory.getLogger(AlertHistorySchemaRepair.class);

    private static final Set<String> KNOWN_COLUMNS = Set.of(
            "id", "event_id", "threshold_id", "user_id", "stock_id", "ticker_symbol",
            "alert_type", "alert_type_label", "threshold_percent", "status", "message",
            "triggered_price", "buy_price", "quantity", "current_valuation",
            "gain_or_loss_amount", "gain_or_loss_percent", "is_cleared",
            "triggered_at", "created_at"
    );

    private final AtomicBoolean repaired = new AtomicBoolean(false);

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof LocalContainerEntityManagerFactoryBean emfBean
                && repaired.compareAndSet(false, true)) {
            DataSource ds = emfBean.getDataSource();
            if (ds != null) {
                repairLegacyColumnsIfNeeded(ds);
            }
        }
        return bean;
    }

    void repairLegacyColumnsIfNeeded(DataSource dataSource) {
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            String product = meta.getDatabaseProductName();
            if (product == null || !product.toLowerCase(Locale.ROOT).contains("mysql")) {
                return;
            }

            try (Statement st = conn.createStatement();
                 ResultSet tables = st.executeQuery("SHOW TABLES LIKE 'alert_history'")) {
                if (!tables.next()) {
                    return;
                }
            }

            Map<String, String[]> existingCols = new HashMap<>();
            List<String> ddlStatements = new ArrayList<>();

            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SHOW COLUMNS FROM alert_history")) {
                while (rs.next()) {
                    String field = rs.getString("Field");
                    String type = rs.getString("Type");
                    String isNullable = rs.getString("Null");
                    String defaultVal = rs.getString("Default");
                    if (field == null) {
                        continue;
                    }
                    String lowerField = field.toLowerCase(Locale.ROOT);
                    existingCols.put(lowerField, new String[]{type, isNullable, defaultVal});
                    if (!KNOWN_COLUMNS.contains(lowerField)
                            && "NO".equalsIgnoreCase(isNullable)
                            && defaultVal == null
                            && type != null
                            && type.matches("[A-Za-z0-9_(), ]+")) {
                        ddlStatements.add("ALTER TABLE alert_history MODIFY COLUMN `" + lowerField + "` " + type + " NULL DEFAULT NULL");
                    }
                }
            }

            if (existingCols.containsKey("alert_type")) {
                ddlStatements.add("ALTER TABLE alert_history MODIFY COLUMN `alert_type` VARCHAR(20) NOT NULL");
            }
            if (existingCols.containsKey("stock_id")) {
                ddlStatements.add("ALTER TABLE alert_history MODIFY COLUMN `stock_id` BIGINT NULL");
            }
            if (existingCols.containsKey("threshold_percent")) {
                ddlStatements.add("ALTER TABLE alert_history MODIFY COLUMN `threshold_percent` DECIMAL(8,2) NULL");
            }
            if (existingCols.containsKey("gain_or_loss_percent")) {
                ddlStatements.add("ALTER TABLE alert_history MODIFY COLUMN `gain_or_loss_percent` DECIMAL(12,2) NULL");
            }
            if (!existingCols.containsKey("message")) {
                ddlStatements.add("ALTER TABLE alert_history ADD COLUMN `message` VARCHAR(500) NOT NULL DEFAULT ''");
            } else {
                ddlStatements.add("ALTER TABLE alert_history MODIFY COLUMN `message` VARCHAR(500) NOT NULL DEFAULT ''");
            }
            if (!existingCols.containsKey("is_cleared")) {
                ddlStatements.add("ALTER TABLE alert_history ADD COLUMN `is_cleared` BIT(1) NOT NULL DEFAULT b'0'");
            }

            for (String sql : ddlStatements) {
                try (Statement st = conn.createStatement()) {
                    st.execute(sql);
                    logger.info("Applied alert_history schema upgrade: {}", sql);
                } catch (Exception ex) {
                    logger.debug("Skipping alert_history DDL [{}]: {}", sql, ex.getMessage());
                }
            }

            try (Statement st = conn.createStatement()) {
                st.executeUpdate("UPDATE alert_history SET `message` = CONCAT(UPPER(`alert_type`), ' Threshold Breached! ', `ticker_symbol`) "
                        + "WHERE `message` IS NULL OR `message` = ''");
                st.executeUpdate("UPDATE alert_history SET `is_cleared` = b'0' WHERE `is_cleared` IS NULL");
            } catch (Exception ex) {
                logger.debug("Skipping alert_history backfill: {}", ex.getMessage());
            }
        } catch (Exception ex) {
            logger.debug("Skipping alert_history pre-Hibernate schema repair: {}", ex.getMessage());
        }
    }
}
