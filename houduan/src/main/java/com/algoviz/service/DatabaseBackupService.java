package com.algoviz.service;

import com.algoviz.entity.SystemConfig;
import com.algoviz.mapper.SystemConfigMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.Blob;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * 数据库备份服务。
 *
 * 支持两种备份模式：
 * 1. schema：仅导出所有数据表的建表结构；
 * 2. full：导出建表结构 + 全部数据。
 *
 * 备份文件以 .sql 形式保存在程序运行目录下的 data/backup 中。
 * 备份任务异步执行：创建后立即返回「进行中」，页面轮询列表即可看到完成状态。
 */
@Service
public class DatabaseBackupService {

    private static final Logger log = LoggerFactory.getLogger(DatabaseBackupService.class);

    /** 文件名时间戳格式 */
    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    /** 列表展示时间格式 */
    private static final DateTimeFormatter DISPLAY_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 单条 INSERT 最多聚合的行数 */
    private static final int MAX_BATCH_ROWS = 200;
    /** 单条 INSERT 最多聚合的字符数（避免超过 max_allowed_packet） */
    private static final int MAX_BATCH_CHARS = 256 * 1024;

    private static final String FULL_PREFIX = "backup_full_";
    private static final String SCHEMA_PREFIX = "backup_schema_";
    private static final String PART_SUFFIX = ".sql.part";
    private static final String DONE_SUFFIX = ".sql";
    private static final String FAILED_SUFFIX = ".sql.failed";
    private static final Pattern SAFE_NAME = Pattern.compile("^[A-Za-z0-9_.-]+$");
    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    /** 备份目录在 system_config 表中的配置键 */
    private static final String DIR_CONFIG_KEY = "backup_dir";

    @Autowired
    private DataSource dataSource;

    @Autowired
    private SystemConfigMapper systemConfigMapper;

    private final AtomicBoolean running = new AtomicBoolean(false);

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "database-backup-worker");
        t.setDaemon(true);
        return t;
    });

    /** 默认备份目录（未配置时使用） */
    private File defaultDir;

    @PostConstruct
    public void init() {
        defaultDir = new File(System.getProperty("user.dir"), "data" + File.separator + "backup");
        try {
            cleanStaleParts(getBackupDir());
        } catch (Exception e) {
            log.warn("[备份] 初始化备份目录失败: {}", e.getMessage());
        }
    }

    /**
     * 获取当前生效的备份目录。
     * 优先读取 system_config 中的 backup_dir 配置，未配置时使用默认目录。
     */
    public File getBackupDir() {
        String configured = null;
        try {
            SystemConfig config = systemConfigMapper.findByKey(DIR_CONFIG_KEY);
            if (config != null) {
                configured = config.getValue();
            }
        } catch (Exception e) {
            log.warn("[备份] 读取备份目录配置失败，使用默认目录: {}", e.getMessage());
        }
        File dir = (configured == null || configured.isBlank())
                ? defaultDir
                : Paths.get(configured.trim()).toAbsolutePath().normalize().toFile();
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("备份目录创建失败：" + dir.getAbsolutePath());
        }
        if (!dir.isDirectory()) {
            throw new IllegalStateException("备份目录不是文件夹：" + dir.getAbsolutePath());
        }
        return dir;
    }

    /** 校验目标目录是否可作为备份目录（自动创建并测试可写） */
    public File checkDirectory(String dirPath) {
        File dir = (dirPath == null || dirPath.isBlank())
                ? defaultDir
                : Paths.get(dirPath.trim()).toAbsolutePath().normalize().toFile();
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalArgumentException("目录创建失败：" + dir.getAbsolutePath());
        }
        if (!dir.isDirectory()) {
            throw new IllegalArgumentException("该路径不是文件夹：" + dir.getAbsolutePath());
        }
        File probe = new File(dir, ".write_test_" + System.nanoTime());
        try {
            if (!probe.createNewFile()) {
                throw new IllegalArgumentException("目录不可写：" + dir.getAbsolutePath());
            }
            probe.delete();
        } catch (IOException e) {
            throw new IllegalArgumentException("目录不可写：" + dir.getAbsolutePath());
        }
        return dir;
    }

    /** 查询备份目录配置 */
    public Map<String, Object> getBackupDirInfo() {
        File dir = getBackupDir();
        SystemConfig config = systemConfigMapper.findByKey(DIR_CONFIG_KEY);
        Map<String, Object> info = new HashMap<>();
        info.put("dir", config == null || config.getValue() == null ? "" : config.getValue());
        info.put("resolvedDir", dir.getAbsolutePath());
        info.put("defaultDir", defaultDir.getAbsolutePath());
        return info;
    }

    /** 保存备份目录配置，留空表示恢复默认目录 */
    public Map<String, Object> updateBackupDir(String dirPath) {
        File target = checkDirectory(dirPath);
        SystemConfig config = systemConfigMapper.findByKey(DIR_CONFIG_KEY);
        if (config == null) {
            config = new SystemConfig();
            config.setKey(DIR_CONFIG_KEY);
            config.setType("string");
            config.setLabel("数据库备份目录");
            config.setDescription("服务器上存放数据库备份文件的目录，留空使用默认目录");
            config.setConfigGroup("backup");
        }
        config.setValue(dirPath == null ? "" : dirPath.trim());
        systemConfigMapper.insertOrUpdate(config);

        Map<String, Object> info = new HashMap<>();
        info.put("dir", config.getValue());
        info.put("resolvedDir", target.getAbsolutePath());
        info.put("defaultDir", defaultDir.getAbsolutePath());
        return info;
    }

    /** 服务重启后，上一次未完成的备份已中断，统一标记为失败，避免页面一直显示「进行中」 */
    private void cleanStaleParts(File dir) {
        File[] staleParts = dir.listFiles((d, n) -> n.endsWith(PART_SUFFIX));
        if (staleParts == null) {
            return;
        }
        for (File part : staleParts) {
            String doneName = part.getName().substring(0, part.getName().length() - ".part".length());
            File failed = new File(dir, doneName + ".failed");
            try {
                Files.move(part.toPath(), failed.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                log.warn("[备份] 中断文件标记失败: {}", part.getName(), e);
            }
        }
    }

    /**
     * 创建备份任务（异步执行）。
     *
     * @param mode schema=仅表结构；full=全部数据（结构 + 数据）
     */
    public Map<String, Object> createBackup(String mode) {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("已有备份任务正在执行，请等待完成后再试");
        }
        boolean full = !"schema".equalsIgnoreCase(mode);
        String base = (full ? FULL_PREFIX : SCHEMA_PREFIX) + LocalDateTime.now().format(FILE_TS);
        File dir = getBackupDir();
        File part = uniquePartFile(dir, base);
        try {
            executor.submit(() -> {
                try {
                    doBackup(part, full);
                } catch (Exception e) {
                    log.error("[备份] 备份失败: {}", part.getName(), e);
                    markFailed(part, e);
                } finally {
                    running.set(false);
                }
            });
        } catch (RuntimeException e) {
            running.set(false);
            throw e;
        }
        return toRecord(part);
    }

    /** 查询备份文件列表，按修改时间倒序 */
    public List<Map<String, Object>> listBackups() {
        List<Map<String, Object>> list = new ArrayList<>();
        File dir = getBackupDir();
        File[] files = dir.listFiles();
        if (files == null) {
            return list;
        }
        List<File> sorted = new ArrayList<>(Arrays.asList(files));
        sorted.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File file : sorted) {
            Map<String, Object> record = toRecord(file);
            if (record != null) {
                list.add(record);
            }
        }
        return list;
    }

    /** 获取可下载的备份文件（仅已完成的 .sql） */
    public File getDownloadFile(String id) {
        if (id == null || !SAFE_NAME.matcher(id).matches() || !id.endsWith(DONE_SUFFIX)) {
            return null;
        }
        File file = new File(getBackupDir(), id);
        return file.isFile() ? file : null;
    }

    /** 删除备份文件（进行中的任务文件被占用时删除会失败） */
    public boolean deleteBackup(String id) {
        if (id == null || !SAFE_NAME.matcher(id).matches()) {
            return false;
        }
        File file = new File(getBackupDir(), id);
        return file.isFile() && file.delete();
    }

    // ==================== 备份执行 ====================

    private void doBackup(File part, boolean full) throws Exception {
        File target = new File(part.getParentFile(), part.getName().substring(0, part.getName().length() - ".part".length()));
        try (Connection conn = dataSource.getConnection()) {
            // 使用一致性快照，避免备份过程中数据变更导致结构/数据不一致。
            // 必须同时关闭 JDBC 自动提交，否则连接归还连接池时事务不会被回滚，
            // 会残留一个长事务，导致后续其他请求读到旧快照、写入无法提交。
            conn.setAutoCommit(false);
            try {
                try (Statement st = conn.createStatement()) {
                    st.execute("SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ");
                    st.execute("START TRANSACTION WITH CONSISTENT SNAPSHOT");
                }

                try (Writer writer = new BufferedWriter(Files.newBufferedWriter(part.toPath(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING), 1024 * 1024)) {
                    writer.write("-- ============================================================\n");
                    writer.write("-- AlgoVize 数据库备份\n");
                    writer.write("-- 备份模式: " + (full ? "全部数据（表结构 + 数据）" : "仅表结构") + "\n");
                    writer.write("-- 备份时间: " + LocalDateTime.now().format(DISPLAY_TS) + "\n");
                    writer.write("-- ============================================================\n\n");
                    writer.write("SET NAMES utf8mb4;\n");
                    writer.write("SET FOREIGN_KEY_CHECKS = 0;\n\n");

                    List<String> tables = listTables(conn);
                    for (String table : tables) {
                        writer.write("-- ----------------------------\n");
                        writer.write("-- Table: " + table + "\n");
                        writer.write("-- ----------------------------\n");
                        writer.write("DROP TABLE IF EXISTS `" + table + "`;\n");
                        writer.write(showCreateTable(conn, table));
                        writer.write(";\n\n");
                        if (full) {
                            dumpTableData(conn, writer, table);
                        }
                    }

                    writer.write("SET FOREIGN_KEY_CHECKS = 1;\n");
                }

                Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                log.info("[备份] 备份完成: {}（{} 字节）", target.getName(), target.length());
            } finally {
                try {
                    conn.rollback();
                } catch (SQLException e) {
                    log.warn("[备份] 回滚快照事务失败: {}", e.getMessage());
                }
                conn.setAutoCommit(true);
            }
        }
    }

    private List<String> listTables(Connection conn) throws SQLException {
        List<String> tables = new ArrayList<>();
        String sql = "SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' ORDER BY table_name";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                tables.add(rs.getString(1));
            }
        }
        return tables;
    }

    private String showCreateTable(Connection conn, String table) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SHOW CREATE TABLE `" + table + "`")) {
            if (rs.next()) {
                return rs.getString(2);
            }
        }
        throw new SQLException("无法读取表结构: " + table);
    }

    private void dumpTableData(Connection conn, Writer writer, String table) throws SQLException, IOException {
        try (Statement st = conn.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            // Integer.MIN_VALUE：MySQL 驱动的流式读取模式，大表不会一次性载入内存
            st.setFetchSize(Integer.MIN_VALUE);
            try (ResultSet rs = st.executeQuery("SELECT * FROM `" + table + "`")) {
                ResultSetMetaData meta = rs.getMetaData();
                int columnCount = meta.getColumnCount();
                StringBuilder columnSql = new StringBuilder();
                for (int i = 1; i <= columnCount; i++) {
                    if (i > 1) {
                        columnSql.append(", ");
                    }
                    columnSql.append('`').append(meta.getColumnName(i)).append('`');
                }

                List<String> rows = new ArrayList<>();
                int rowChars = 0;
                while (rs.next()) {
                    String row = buildRowSql(rs, columnCount);
                    rows.add(row);
                    rowChars += row.length();
                    if (rows.size() >= MAX_BATCH_ROWS || rowChars >= MAX_BATCH_CHARS) {
                        writeBatch(writer, table, columnSql.toString(), rows);
                        rows.clear();
                        rowChars = 0;
                    }
                }
                if (!rows.isEmpty()) {
                    writeBatch(writer, table, columnSql.toString(), rows);
                }
            }
        }
    }

    private void writeBatch(Writer writer, String table, String columnSql, List<String> rows) throws IOException {
        writer.write("INSERT INTO `" + table + "` (" + columnSql + ") VALUES\n");
        for (int i = 0; i < rows.size(); i++) {
            writer.write(rows.get(i));
            writer.write(i < rows.size() - 1 ? ",\n" : ";\n");
        }
        writer.write("\n");
    }

    private String buildRowSql(ResultSet rs, int columnCount) throws SQLException {
        StringBuilder sb = new StringBuilder("(");
        for (int i = 1; i <= columnCount; i++) {
            if (i > 1) {
                sb.append(',');
            }
            sb.append(toSqlLiteral(rs, i));
        }
        return sb.append(')').toString();
    }

    private String toSqlLiteral(ResultSet rs, int index) throws SQLException {
        Object value = rs.getObject(index);
        if (value == null) {
            return "NULL";
        }
        if (value instanceof byte[] bytes) {
            return "0x" + toHex(bytes);
        }
        if (value instanceof Blob blob) {
            return "0x" + toHex(blob.getBytes(1, (int) blob.length()));
        }
        if (value instanceof Clob clob) {
            return quote(clob.getSubString(1, (int) clob.length()));
        }
        if (value instanceof Boolean bool) {
            return bool ? "1" : "0";
        }
        if (value instanceof Number) {
            return value.toString();
        }
        if (value instanceof LocalDateTime dateTime) {
            return quote(dateTime.format(DISPLAY_TS));
        }
        if (value instanceof LocalDate || value instanceof LocalTime
                || value instanceof Timestamp || value instanceof java.sql.Date || value instanceof Time) {
            return quote(value.toString());
        }
        return quote(value.toString());
    }

    private String quote(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 16);
        sb.append('\'');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\'' -> sb.append("''");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\u001a' -> sb.append("\\Z");
                default -> sb.append(c);
            }
        }
        return sb.append('\'').toString();
    }

    private String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(HEX[(b >> 4) & 0x0F]).append(HEX[b & 0x0F]);
        }
        return sb.toString();
    }

    private File uniquePartFile(File dir, String base) {
        File part = new File(dir, base + PART_SUFFIX);
        int index = 2;
        while (part.exists()) {
            part = new File(dir, base + "_" + index + PART_SUFFIX);
            index++;
        }
        return part;
    }

    private void markFailed(File part, Exception error) {
        try {
            String name = part.getName();
            if (!name.endsWith(".part") || !part.isFile()) {
                return;
            }
            String failedName = name.substring(0, name.length() - ".part".length()) + ".failed";
            File failed = new File(part.getParentFile(), failedName);
            Files.move(part.toPath(), failed.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(failed.toPath(),
                    "\n-- 备份失败: " + error.getClass().getSimpleName() + ": "
                            + (error.getMessage() == null ? "" : error.getMessage()) + "\n",
                    StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        } catch (IOException e) {
            log.warn("[备份] 失败标记写入异常: {}", part.getName(), e);
        }
    }

    // ==================== 列表记录 ====================

    private Map<String, Object> toRecord(File file) {
        String name = file.getName();
        String status;
        String base;
        if (name.endsWith(PART_SUFFIX)) {
            status = "processing";
            base = name.substring(0, name.length() - ".sql.part".length());
        } else if (name.endsWith(FAILED_SUFFIX)) {
            status = "failed";
            base = name.substring(0, name.length() - ".sql.failed".length());
        } else if (name.endsWith(DONE_SUFFIX)) {
            status = "completed";
            base = name.substring(0, name.length() - ".sql".length());
        } else {
            return null;
        }

        String mode;
        if (base.startsWith(FULL_PREFIX)) {
            mode = "full";
        } else if (base.startsWith(SCHEMA_PREFIX)) {
            mode = "schema";
        } else {
            return null;
        }

        Map<String, Object> record = new HashMap<>();
        record.put("id", name);
        record.put("name", name);
        record.put("size", file.length());
        record.put("mode", mode);
        record.put("status", status);
        // 任务刚提交时文件可能还未创建，lastModified 为 0，此时用当前时间兜底
        long timestamp = file.lastModified() > 0 ? file.lastModified() : System.currentTimeMillis();
        record.put("createTime", LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(timestamp), java.time.ZoneId.systemDefault()).format(DISPLAY_TS));
        return record;
    }
}
