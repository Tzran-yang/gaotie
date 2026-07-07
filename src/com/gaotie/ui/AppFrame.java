package com.gaotie.ui;

import com.gaotie.db.Db;
import com.gaotie.util.Hashing;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppFrame extends JFrame {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DecimalFormat MONEY = new DecimalFormat("0.00");

    private final Db db;
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private User currentUser;

    private JTextField loginPhone;
    private JPasswordField loginPassword;
    private JTable trainTable;
    private DefaultTableModel trainModel;
    private JTextField fromField;
    private JTextField toField;
    private JTextField dateField;
    private JComboBox<String> typeFilter;
    private JTable orderTable;
    private DefaultTableModel orderModel;
    private JTable passengerTable;
    private DefaultTableModel passengerModel;
    private JTable noticeTable;
    private DefaultTableModel noticeModel;
    private JLabel statusLabel;

    public AppFrame(Db db) {
        super("高铁订票系统");
        this.db = db;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 720));
        setLocationRelativeTo(null);
        setContentPane(root);
        root.add(buildLoginPanel(), "login");
        if (!db.hasConfig() || !db.canConnect()) {
            showSetupDialog();
        }
        cards.show(root, "login");
        new Timer(60000, e -> safeReleaseExpired()).start();
    }

    private JPanel buildLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        JPanel box = new JPanel(new GridBagLayout());
        box.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(205, 213, 224)),
                BorderFactory.createEmptyBorder(28, 34, 28, 34)));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(8, 8, 8, 8);
        c.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("高铁订票系统", SwingConstants.CENTER);
        title.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 26));
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        box.add(title, c);

        c.gridwidth = 1;
        c.gridy++;
        c.gridx = 0;
        box.add(new JLabel("手机号"), c);
        loginPhone = new JTextField(22);
        c.gridx = 1;
        box.add(loginPhone, c);

        c.gridy++;
        c.gridx = 0;
        box.add(new JLabel("密码"), c);
        loginPassword = new JPasswordField(22);
        c.gridx = 1;
        box.add(loginPassword, c);

        JButton login = new JButton("登录");
        JButton register = new JButton("注册账号");
        JButton setup = new JButton("数据库设置");
        login.addActionListener(e -> login());
        register.addActionListener(e -> showRegisterDialog());
        setup.addActionListener(e -> showSetupDialog());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        actions.add(login);
        actions.add(register);
        actions.add(setup);
        c.gridy++;
        c.gridx = 0;
        c.gridwidth = 2;
        box.add(actions, c);

        JLabel tip = new JLabel("首次使用请先配置 MySQL；系统会自动建库并导入示例车次。", SwingConstants.CENTER);
        tip.setForeground(new Color(83, 96, 121));
        c.gridy++;
        box.add(tip, c);

        panel.add(box);
        return panel;
    }

    private JPanel buildMainPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JLabel title = new JLabel("高铁订票系统");
        title.setFont(new Font("Microsoft YaHei UI", Font.BOLD, 22));
        statusLabel = new JLabel("当前用户：" + currentUser.username + "  " + currentUser.phone);
        JButton logout = new JButton("退出登录");
        logout.addActionListener(e -> {
            currentUser = null;
            cards.show(root, "login");
        });
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        right.add(statusLabel);
        right.add(logout);
        top.add(title, BorderLayout.WEST);
        top.add(right, BorderLayout.EAST);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("车票查询", buildSearchPanel());
        tabs.addTab("我的订单", buildOrdersPanel());
        tabs.addTab("常用乘车人", buildPassengersPanel());
        tabs.addTab("通知中心", buildNoticesPanel());
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == 1) loadOrders();
            if (tabs.getSelectedIndex() == 2) loadPassengers();
            if (tabs.getSelectedIndex() == 3) loadNotices();
        });
        panel.add(top, BorderLayout.NORTH);
        panel.add(tabs, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSearchPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        fromField = new JTextField("北京", 10);
        toField = new JTextField("重庆", 10);
        dateField = new JTextField(LocalDate.now().plusDays(1).format(DATE), 10);
        typeFilter = new JComboBox<>(new String[]{"全部", "高铁", "动车"});
        JButton search = new JButton("查询车次");
        JButton book = new JButton("预订车票");
        search.addActionListener(e -> loadTrains());
        book.addActionListener(e -> showBookDialog());
        filters.add(new JLabel("出发地"));
        filters.add(fromField);
        filters.add(new JLabel("目的地"));
        filters.add(toField);
        filters.add(new JLabel("出发日期"));
        filters.add(dateField);
        filters.add(new JLabel("车次类型"));
        filters.add(typeFilter);
        filters.add(search);
        filters.add(book);

        trainModel = new DefaultTableModel(new Object[]{"ID", "车次", "类型", "出发站", "到达站", "出发时间", "到达时间", "历时", "一等座", "二等座", "无座"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        trainTable = new JTable(trainModel);
        trainTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        trainTable.removeColumn(trainTable.getColumnModel().getColumn(0));
        trainTable.setRowHeight(28);
        panel.add(filters, BorderLayout.NORTH);
        panel.add(new JScrollPane(trainTable), BorderLayout.CENTER);
        SwingUtilities.invokeLater(this::loadTrains);
        return panel;
    }

    private JPanel buildOrdersPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        JButton refresh = new JButton("刷新");
        JButton pay = new JButton("支付");
        JButton cancel = new JButton("取消订单");
        JButton refund = new JButton("退票");
        JButton change = new JButton("改签");
        refresh.addActionListener(e -> loadOrders());
        pay.addActionListener(e -> paySelectedOrder());
        cancel.addActionListener(e -> cancelSelectedOrder());
        refund.addActionListener(e -> refundSelectedOrder());
        change.addActionListener(e -> changeSelectedOrder());
        actions.add(refresh);
        actions.add(pay);
        actions.add(cancel);
        actions.add(refund);
        actions.add(change);

        orderModel = new DefaultTableModel(new Object[]{"ID", "订单号", "车次", "出发", "到达", "乘车人", "座位", "金额", "状态", "支付截止"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        orderTable = new JTable(orderModel);
        orderTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        orderTable.removeColumn(orderTable.getColumnModel().getColumn(0));
        orderTable.setRowHeight(30);
        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(orderTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildPassengersPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        JButton add = new JButton("添加乘车人");
        JButton del = new JButton("删除乘车人");
        JButton refresh = new JButton("刷新");
        add.addActionListener(e -> showPassengerDialog());
        del.addActionListener(e -> deletePassenger());
        refresh.addActionListener(e -> loadPassengers());
        actions.add(add);
        actions.add(del);
        actions.add(refresh);

        passengerModel = new DefaultTableModel(new Object[]{"ID", "姓名", "身份证号", "手机号", "状态"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        passengerTable = new JTable(passengerModel);
        passengerTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        passengerTable.removeColumn(passengerTable.getColumnModel().getColumn(0));
        passengerTable.setRowHeight(28);
        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(passengerTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildNoticesPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JButton refresh = new JButton("刷新通知");
        refresh.addActionListener(e -> loadNotices());
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(refresh);
        noticeModel = new DefaultTableModel(new Object[]{"时间", "标题", "内容"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        noticeTable = new JTable(noticeModel);
        noticeTable.setRowHeight(30);
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(noticeTable), BorderLayout.CENTER);
        return panel;
    }

    private void showSetupDialog() {
        Db.Config cfg = db.getConfig();
        JPanel form = new JPanel(new GridBagLayout());
        JTextField host = new JTextField(cfg.host, 18);
        JTextField port = new JTextField(cfg.port, 18);
        JTextField database = new JTextField(cfg.database, 18);
        JTextField user = new JTextField(cfg.user, 18);
        JPasswordField password = new JPasswordField(cfg.password, 18);
        addFormRow(form, 0, "主机", host);
        addFormRow(form, 1, "端口", port);
        addFormRow(form, 2, "数据库", database);
        addFormRow(form, 3, "账号", user);
        addFormRow(form, 4, "密码", password);
        int ok = JOptionPane.showConfirmDialog(this, form, "MySQL 数据库设置", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) {
            return;
        }
        Db.Config next = new Db.Config();
        next.host = host.getText().trim();
        next.port = port.getText().trim();
        next.database = database.getText().trim();
        next.user = user.getText().trim();
        next.password = new String(password.getPassword());
        try {
            db.initialize(next);
            JOptionPane.showMessageDialog(this, "数据库初始化完成，已导入示例车次。");
        } catch (Exception ex) {
            showError("数据库连接或初始化失败", ex);
        }
    }

    private void showRegisterDialog() {
        JPanel form = new JPanel(new GridBagLayout());
        JTextField name = new JTextField(18);
        JTextField phone = new JTextField(18);
        JTextField real = new JTextField(18);
        JPasswordField password = new JPasswordField(18);
        addFormRow(form, 0, "用户名", name);
        addFormRow(form, 1, "手机号", phone);
        addFormRow(form, 2, "真实姓名", real);
        addFormRow(form, 3, "密码", password);
        int ok = JOptionPane.showConfirmDialog(this, form, "注册账号", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        if (isBlank(name.getText()) || isBlank(phone.getText()) || password.getPassword().length < 6) {
            JOptionPane.showMessageDialog(this, "请填写用户名、手机号，密码至少 6 位。");
            return;
        }
        String sql = "INSERT INTO users(username, phone, password_hash, real_name) VALUES(?,?,?,?)";
        try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name.getText().trim());
            ps.setString(2, phone.getText().trim());
            ps.setString(3, Hashing.sha256(new String(password.getPassword())));
            ps.setString(4, real.getText().trim());
            ps.executeUpdate();
            JOptionPane.showMessageDialog(this, "注册成功，请登录。");
            loginPhone.setText(phone.getText().trim());
        } catch (Exception ex) {
            showError("注册失败，手机号可能已存在", ex);
        }
    }

    private void login() {
        if (!db.hasConfig() || !db.canConnect()) {
            showSetupDialog();
            if (!db.canConnect()) return;
        }
        String sql = "SELECT id, username, phone FROM users WHERE phone=? AND password_hash=?";
        try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, loginPhone.getText().trim());
            ps.setString(2, Hashing.sha256(new String(loginPassword.getPassword())));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    JOptionPane.showMessageDialog(this, "手机号或密码错误。");
                    return;
                }
                currentUser = new User(rs.getLong("id"), rs.getString("username"), rs.getString("phone"));
            }
            root.add(buildMainPanel(), "main");
            cards.show(root, "main");
            releaseExpiredOrders();
        } catch (Exception ex) {
            showError("登录失败", ex);
        }
    }

    private void loadTrains() {
        if (currentUser == null && !db.canConnect()) return;
        trainModel.setRowCount(0);
        try {
            releaseExpiredOrders();
            String type = (String) typeFilter.getSelectedItem();
            StringBuilder sql = new StringBuilder();
            sql.append("SELECT t.id, t.train_no, t.train_type, t.origin_station, t.dest_station, t.depart_time, t.arrive_time,")
                    .append(" SUM(CASE WHEN s.seat_type='一等座' AND s.status='AVAILABLE' THEN 1 ELSE 0 END) first_left,")
                    .append(" MIN(CASE WHEN s.seat_type='一等座' THEN s.price END) first_price,")
                    .append(" SUM(CASE WHEN s.seat_type='二等座' AND s.status='AVAILABLE' THEN 1 ELSE 0 END) second_left,")
                    .append(" MIN(CASE WHEN s.seat_type='二等座' THEN s.price END) second_price,")
                    .append(" SUM(CASE WHEN s.seat_type='无座' AND s.status='AVAILABLE' THEN 1 ELSE 0 END) stand_left,")
                    .append(" MIN(CASE WHEN s.seat_type='无座' THEN s.price END) stand_price")
                    .append(" FROM trains t JOIN train_seats s ON s.train_id=t.id")
                    .append(" WHERE t.origin_station LIKE ? AND t.dest_station LIKE ? AND DATE(t.depart_time)=?");
            if (!"全部".equals(type)) sql.append(" AND t.train_type=?");
            sql.append(" GROUP BY t.id ORDER BY t.depart_time");
            try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                ps.setString(1, "%" + fromField.getText().trim() + "%");
                ps.setString(2, "%" + toField.getText().trim() + "%");
                ps.setString(3, dateField.getText().trim());
                if (!"全部".equals(type)) ps.setString(4, type);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        LocalDateTime depart = rs.getTimestamp("depart_time").toLocalDateTime();
                        LocalDateTime arrive = rs.getTimestamp("arrive_time").toLocalDateTime();
                        trainModel.addRow(new Object[]{
                                rs.getLong("id"),
                                rs.getString("train_no"),
                                rs.getString("train_type"),
                                rs.getString("origin_station"),
                                rs.getString("dest_station"),
                                depart.format(DATE_TIME),
                                arrive.format(DATE_TIME),
                                formatDuration(Duration.between(depart, arrive)),
                                seatSummary(rs.getInt("first_left"), rs.getBigDecimal("first_price")),
                                seatSummary(rs.getInt("second_left"), rs.getBigDecimal("second_price")),
                                seatSummary(rs.getInt("stand_left"), rs.getBigDecimal("stand_price"))
                        });
                    }
                }
            }
        } catch (Exception ex) {
            showError("查询车次失败", ex);
        }
    }

    private void showBookDialog() {
        int row = selectedModelRow(trainTable);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "请先选择一趟车次。");
            return;
        }
        long trainId = ((Number) trainModel.getValueAt(row, 0)).longValue();
        List<Passenger> passengers = fetchPassengers();
        if (passengers.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请先添加常用乘车人。");
            showPassengerDialog();
            return;
        }

        JDialog dialog = new JDialog(this, "预订车票", true);
        dialog.setLayout(new BorderLayout(10, 10));
        JPanel form = new JPanel(new GridBagLayout());
        JComboBox<String> seatType = new JComboBox<>(new String[]{"二等座", "一等座", "无座"});
        JComboBox<String> pref = new JComboBox<>(new String[]{"自动分配", "靠窗", "过道"});
        JSpinner qty = new JSpinner(new SpinnerNumberModel(1, 1, Math.max(1, passengers.size()), 1));
        addFormRow(form, 0, "席别", seatType);
        addFormRow(form, 1, "座位偏好", pref);
        addFormRow(form, 2, "购票数量", qty);

        JPanel checks = new JPanel(new GridBagLayout());
        List<JCheckBox> boxes = new ArrayList<>();
        for (int i = 0; i < passengers.size(); i++) {
            Passenger p = passengers.get(i);
            JCheckBox cb = new JCheckBox(p.name + "  " + maskId(p.idNo));
            if (i == 0) cb.setSelected(true);
            boxes.add(cb);
            GridBagConstraints gc = new GridBagConstraints();
            gc.gridx = 0;
            gc.gridy = i;
            gc.anchor = GridBagConstraints.WEST;
            checks.add(cb, gc);
        }
        checks.setBorder(BorderFactory.createTitledBorder("选择乘车人"));
        JButton submit = new JButton("提交订单");
        JButton cancel = new JButton("关闭");
        submit.addActionListener(e -> {
            List<Passenger> selected = new ArrayList<>();
            for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isSelected()) selected.add(passengers.get(i));
            if (selected.size() != ((Number) qty.getValue()).intValue()) {
                JOptionPane.showMessageDialog(dialog, "选择的乘车人数需要等于购票数量。");
                return;
            }
            try {
                String orderNo = createOrder(trainId, (String) seatType.getSelectedItem(), (String) pref.getSelectedItem(), selected);
                JOptionPane.showMessageDialog(dialog, "订单已生成：" + orderNo + "\n请在 10 分钟内完成支付。");
                dialog.dispose();
                loadOrders();
            } catch (Exception ex) {
                showError("提交订单失败", ex);
            }
        });
        cancel.addActionListener(e -> dialog.dispose());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(submit);
        actions.add(cancel);
        dialog.add(form, BorderLayout.NORTH);
        dialog.add(new JScrollPane(checks), BorderLayout.CENTER);
        dialog.add(actions, BorderLayout.SOUTH);
        dialog.setSize(430, 430);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private String createOrder(long trainId, String seatType, String preference, List<Passenger> passengers) throws Exception {
        String orderNo = "GT" + System.currentTimeMillis();
        try (Connection conn = db.connect()) {
            conn.setAutoCommit(false);
            try {
                List<Seat> seats = allocateSeats(conn, trainId, seatType, preference, passengers.size());
                if (seats.size() < passengers.size()) {
                    throw new IllegalStateException("余票不足，请重新选择席别或车次。");
                }
                BigDecimal total = BigDecimal.ZERO;
                for (Seat s : seats) total = total.add(s.price);
                long orderId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO orders(order_no,user_id,train_id,total_amount,status,pay_deadline) VALUES(?,?,?,?,?,DATE_ADD(NOW(), INTERVAL 10 MINUTE))",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, orderNo);
                    ps.setLong(2, currentUser.id);
                    ps.setLong(3, trainId);
                    ps.setBigDecimal(4, total);
                    ps.setString(5, "PENDING_PAYMENT");
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        orderId = rs.getLong(1);
                    }
                }
                for (int i = 0; i < passengers.size(); i++) {
                    Passenger p = passengers.get(i);
                    Seat s = seats.get(i);
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE train_seats SET status='LOCKED', locked_until=DATE_ADD(NOW(), INTERVAL 10 MINUTE), order_id=? WHERE id=? AND status='AVAILABLE'")) {
                        ps.setLong(1, orderId);
                        ps.setLong(2, s.id);
                        if (ps.executeUpdate() != 1) throw new IllegalStateException("座位锁定失败，请重试。");
                    }
                    try (PreparedStatement ps = conn.prepareStatement("INSERT INTO tickets(order_id, passenger_id, seat_id, passenger_name, id_no, seat_type, price, status) VALUES(?,?,?,?,?,?,?,'PENDING')")) {
                        ps.setLong(1, orderId);
                        ps.setLong(2, p.id);
                        ps.setLong(3, s.id);
                        ps.setString(4, p.name);
                        ps.setString(5, p.idNo);
                        ps.setString(6, s.seatType);
                        ps.setBigDecimal(7, s.price);
                        ps.executeUpdate();
                    }
                }
                addNotice(conn, currentUser.id, "订单待支付", "订单 " + orderNo + " 已生成，请在 10 分钟内完成支付。");
                conn.commit();
                return orderNo;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private List<Seat> allocateSeats(Connection conn, long trainId, String seatType, String preference, int count) throws Exception {
        List<Seat> result = new ArrayList<>();
        String pattern = null;
        if ("靠窗".equals(preference) && !"无座".equals(seatType)) pattern = "%A";
        if ("过道".equals(preference) && !"无座".equals(seatType)) pattern = "%C";
        String sql = "SELECT id, seat_type, carriage_no, seat_no, price FROM train_seats WHERE train_id=? AND seat_type=? AND status='AVAILABLE'";
        if (pattern != null) sql += " AND seat_no LIKE ?";
        sql += " ORDER BY carriage_no, seat_no LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, trainId);
            ps.setString(2, seatType);
            int idx = 3;
            if (pattern != null) ps.setString(idx++, pattern);
            ps.setInt(idx, count);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(readSeat(rs));
            }
        }
        if (result.size() < count && pattern != null) {
            result.clear();
            try (PreparedStatement ps = conn.prepareStatement("SELECT id, seat_type, carriage_no, seat_no, price FROM train_seats WHERE train_id=? AND seat_type=? AND status='AVAILABLE' ORDER BY carriage_no, seat_no LIMIT ?")) {
                ps.setLong(1, trainId);
                ps.setString(2, seatType);
                ps.setInt(3, count);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) result.add(readSeat(rs));
                }
            }
        }
        return result;
    }

    private Seat readSeat(ResultSet rs) throws SQLException {
        return new Seat(rs.getLong("id"), rs.getString("seat_type"), rs.getString("carriage_no"), rs.getString("seat_no"), rs.getBigDecimal("price"));
    }

    private void loadOrders() {
        if (orderModel == null) return;
        orderModel.setRowCount(0);
        try {
            releaseExpiredOrders();
            String sql = "SELECT o.id,o.order_no,tr.train_no,tr.origin_station,tr.dest_station,tr.depart_time,tr.arrive_time,o.total_amount,o.status,o.pay_deadline,"
                    + " GROUP_CONCAT(t.passenger_name ORDER BY t.id SEPARATOR '、') passengers,"
                    + " GROUP_CONCAT(CONCAT(s.carriage_no,'车',s.seat_no,' ',t.seat_type) ORDER BY t.id SEPARATOR '；') seats"
                    + " FROM orders o JOIN trains tr ON tr.id=o.train_id JOIN tickets t ON t.order_id=o.id JOIN train_seats s ON s.id=t.seat_id"
                    + " WHERE o.user_id=? GROUP BY o.id ORDER BY o.created_at DESC";
            try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, currentUser.id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Timestamp deadline = rs.getTimestamp("pay_deadline");
                        orderModel.addRow(new Object[]{
                                rs.getLong("id"),
                                rs.getString("order_no"),
                                rs.getString("train_no"),
                                rs.getString("origin_station") + " " + rs.getTimestamp("depart_time").toLocalDateTime().format(DATE_TIME),
                                rs.getString("dest_station") + " " + rs.getTimestamp("arrive_time").toLocalDateTime().format(DATE_TIME),
                                rs.getString("passengers"),
                                rs.getString("seats"),
                                MONEY.format(rs.getBigDecimal("total_amount")),
                                statusText(rs.getString("status")),
                                deadline == null ? "" : deadline.toLocalDateTime().format(DATE_TIME)
                        });
                    }
                }
            }
        } catch (Exception ex) {
            showError("加载订单失败", ex);
        }
    }

    private void paySelectedOrder() {
        long id = selectedOrderId();
        if (id < 0) return;
        String[] methods = {"支付宝", "微信支付", "银行卡"};
        String method = (String) JOptionPane.showInputDialog(this, "选择支付方式", "在线支付", JOptionPane.PLAIN_MESSAGE, null, methods, methods[0]);
        if (method == null) return;
        try (Connection conn = db.connect()) {
            conn.setAutoCommit(false);
            try {
                OrderState state = fetchOrderState(conn, id);
                if (!"PENDING_PAYMENT".equals(state.status)) throw new IllegalStateException("只有待支付订单可以支付。");
                if (state.deadline != null && state.deadline.toLocalDateTime().isBefore(LocalDateTime.now())) {
                    cancelOrder(conn, id, "支付超时");
                    conn.commit();
                    JOptionPane.showMessageDialog(this, "订单已超时并自动取消。");
                    loadOrders();
                    return;
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE orders SET status='PAID', paid_at=NOW(), pay_method=? WHERE id=?")) {
                    ps.setString(1, method);
                    ps.setLong(2, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE tickets SET status='ISSUED' WHERE order_id=?")) {
                    ps.setLong(1, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE train_seats SET status='SOLD', locked_until=NULL WHERE order_id=?")) {
                    ps.setLong(1, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO payments(order_id,method,amount,status) VALUES(?,?,?,'SUCCESS')")) {
                    ps.setLong(1, id);
                    ps.setString(2, method);
                    ps.setBigDecimal(3, state.amount);
                    ps.executeUpdate();
                }
                addNotice(conn, currentUser.id, "出票成功", "订单 " + state.orderNo + " 已支付出票，可在我的订单中查看。");
                conn.commit();
                JOptionPane.showMessageDialog(this, "支付成功，已出票。");
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception ex) {
            showError("支付失败", ex);
        }
        loadOrders();
        loadTrains();
    }

    private void cancelSelectedOrder() {
        long id = selectedOrderId();
        if (id < 0) return;
        if (JOptionPane.showConfirmDialog(this, "确定取消该订单吗？") != JOptionPane.OK_OPTION) return;
        try (Connection conn = db.connect()) {
            conn.setAutoCommit(false);
            try {
                OrderState state = fetchOrderState(conn, id);
                if (!"PENDING_PAYMENT".equals(state.status)) throw new IllegalStateException("只有待支付订单可以取消。");
                cancelOrder(conn, id, "用户取消");
                conn.commit();
                JOptionPane.showMessageDialog(this, "订单已取消，座位已释放。");
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception ex) {
            showError("取消订单失败", ex);
        }
        loadOrders();
        loadTrains();
    }

    private void refundSelectedOrder() {
        long id = selectedOrderId();
        if (id < 0) return;
        try (Connection conn = db.connect()) {
            OrderState state = fetchOrderState(conn, id);
            if (!"PAID".equals(state.status) && !"CHANGED".equals(state.status)) throw new IllegalStateException("只有已出票订单可以退票。");
            BigDecimal feeRate = refundRate(state.departTime.toLocalDateTime());
            BigDecimal fee = state.amount.multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal refund = state.amount.subtract(fee);
            int ok = JOptionPane.showConfirmDialog(this, "退票手续费：" + MONEY.format(fee) + " 元\n预计退款：" + MONEY.format(refund) + " 元\n确定退票吗？");
            if (ok != JOptionPane.OK_OPTION) return;
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE orders SET status='REFUNDED' WHERE id=?")) {
                    ps.setLong(1, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE tickets SET status='REFUNDED' WHERE order_id=?")) {
                    ps.setLong(1, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE train_seats SET status='AVAILABLE', locked_until=NULL, order_id=NULL WHERE order_id=?")) {
                    ps.setLong(1, id);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO payments(order_id,method,amount,status) VALUES(?,'原路退款',?,'REFUND')")) {
                    ps.setLong(1, id);
                    ps.setBigDecimal(2, refund.negate());
                    ps.executeUpdate();
                }
                addNotice(conn, currentUser.id, "退票成功", "订单 " + state.orderNo + " 已退票，退款 " + MONEY.format(refund) + " 元。");
                conn.commit();
                JOptionPane.showMessageDialog(this, "退票成功。");
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception ex) {
            showError("退票失败", ex);
        }
        loadOrders();
        loadTrains();
    }

    private void changeSelectedOrder() {
        long oldId = selectedOrderId();
        if (oldId < 0) return;
        OrderChangeData data;
        try (Connection conn = db.connect()) {
            data = fetchOrderChangeData(conn, oldId);
            if (!"PAID".equals(data.status) && !"CHANGED".equals(data.status)) throw new IllegalStateException("只有已出票订单可以改签。");
        } catch (Exception ex) {
            showError("改签失败", ex);
            return;
        }
        JDialog dialog = new JDialog(this, "改签订单 " + data.orderNo, true);
        dialog.setLayout(new BorderLayout(10, 10));
        DefaultTableModel model = new DefaultTableModel(new Object[]{"ID", "车次", "类型", "出发时间", "到达时间", "一等座", "二等座", "无座"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.removeColumn(table.getColumnModel().getColumn(0));
        JComboBox<String> seatType = new JComboBox<>(new String[]{data.seatType, "二等座", "一等座", "无座"});
        JButton refresh = new JButton("刷新可改签车次");
        JButton submit = new JButton("确认改签");
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel(data.origin + " 到 " + data.dest + "，" + data.departDate + "，乘车人 " + data.passengers.size() + " 人"));
        top.add(new JLabel("新席别"));
        top.add(seatType);
        top.add(refresh);
        refresh.addActionListener(e -> loadChangeCandidates(model, data, (String) seatType.getSelectedItem()));
        submit.addActionListener(e -> {
            int row = selectedModelRow(table);
            if (row < 0) {
                JOptionPane.showMessageDialog(dialog, "请选择新的车次。");
                return;
            }
            long newTrainId = ((Number) model.getValueAt(row, 0)).longValue();
            try {
                String msg = performChange(data, newTrainId, (String) seatType.getSelectedItem());
                JOptionPane.showMessageDialog(dialog, msg);
                dialog.dispose();
                loadOrders();
                loadTrains();
            } catch (Exception ex) {
                showError("改签失败", ex);
            }
        });
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(submit);
        dialog.add(top, BorderLayout.NORTH);
        dialog.add(new JScrollPane(table), BorderLayout.CENTER);
        dialog.add(bottom, BorderLayout.SOUTH);
        dialog.setSize(820, 430);
        dialog.setLocationRelativeTo(this);
        loadChangeCandidates(model, data, data.seatType);
        dialog.setVisible(true);
    }

    private void loadChangeCandidates(DefaultTableModel model, OrderChangeData data, String seatType) {
        model.setRowCount(0);
        String sql = "SELECT t.id,t.train_no,t.train_type,t.depart_time,t.arrive_time,"
                + " SUM(CASE WHEN s.seat_type='一等座' AND s.status='AVAILABLE' THEN 1 ELSE 0 END) first_left,"
                + " MIN(CASE WHEN s.seat_type='一等座' THEN s.price END) first_price,"
                + " SUM(CASE WHEN s.seat_type='二等座' AND s.status='AVAILABLE' THEN 1 ELSE 0 END) second_left,"
                + " MIN(CASE WHEN s.seat_type='二等座' THEN s.price END) second_price,"
                + " SUM(CASE WHEN s.seat_type='无座' AND s.status='AVAILABLE' THEN 1 ELSE 0 END) stand_left,"
                + " MIN(CASE WHEN s.seat_type='无座' THEN s.price END) stand_price"
                + " FROM trains t JOIN train_seats s ON s.train_id=t.id"
                + " WHERE t.origin_station=? AND t.dest_station=? AND DATE(t.depart_time)=? AND t.id<>?"
                + " GROUP BY t.id ORDER BY t.depart_time";
        try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, data.origin);
            ps.setString(2, data.dest);
            ps.setString(3, data.departDate);
            ps.setLong(4, data.trainId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int chosenLeft = "一等座".equals(seatType) ? rs.getInt("first_left") : ("无座".equals(seatType) ? rs.getInt("stand_left") : rs.getInt("second_left"));
                    if (chosenLeft < data.passengers.size()) continue;
                    model.addRow(new Object[]{
                            rs.getLong("id"),
                            rs.getString("train_no"),
                            rs.getString("train_type"),
                            rs.getTimestamp("depart_time").toLocalDateTime().format(DATE_TIME),
                            rs.getTimestamp("arrive_time").toLocalDateTime().format(DATE_TIME),
                            seatSummary(rs.getInt("first_left"), rs.getBigDecimal("first_price")),
                            seatSummary(rs.getInt("second_left"), rs.getBigDecimal("second_price")),
                            seatSummary(rs.getInt("stand_left"), rs.getBigDecimal("stand_price"))
                    });
                }
            }
        } catch (Exception ex) {
            showError("加载可改签车次失败", ex);
        }
    }

    private String performChange(OrderChangeData data, long newTrainId, String newSeatType) throws Exception {
        try (Connection conn = db.connect()) {
            conn.setAutoCommit(false);
            try {
                List<Seat> newSeats = allocateSeats(conn, newTrainId, newSeatType, "自动分配", data.passengers.size());
                if (newSeats.size() < data.passengers.size()) throw new IllegalStateException("新车次余票不足。");
                BigDecimal newTotal = BigDecimal.ZERO;
                for (Seat s : newSeats) newTotal = newTotal.add(s.price);
                BigDecimal diff = newTotal.subtract(data.amount).setScale(2, RoundingMode.HALF_UP);

                try (PreparedStatement ps = conn.prepareStatement("UPDATE train_seats SET status='AVAILABLE', locked_until=NULL, order_id=NULL WHERE order_id=?")) {
                    ps.setLong(1, data.orderId);
                    ps.executeUpdate();
                }
                for (int i = 0; i < data.passengers.size(); i++) {
                    TicketPassenger tp = data.passengers.get(i);
                    Seat seat = newSeats.get(i);
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE train_seats SET status='SOLD', locked_until=NULL, order_id=? WHERE id=? AND status='AVAILABLE'")) {
                        ps.setLong(1, data.orderId);
                        ps.setLong(2, seat.id);
                        if (ps.executeUpdate() != 1) throw new IllegalStateException("新座位锁定失败。");
                    }
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE tickets SET seat_id=?, seat_type=?, price=?, status='ISSUED' WHERE id=?")) {
                        ps.setLong(1, seat.id);
                        ps.setString(2, seat.seatType);
                        ps.setBigDecimal(3, seat.price);
                        ps.setLong(4, tp.ticketId);
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE orders SET train_id=?, total_amount=?, status='CHANGED' WHERE id=?")) {
                    ps.setLong(1, newTrainId);
                    ps.setBigDecimal(2, newTotal);
                    ps.setLong(3, data.orderId);
                    ps.executeUpdate();
                }
                if (diff.compareTo(BigDecimal.ZERO) != 0) {
                    try (PreparedStatement ps = conn.prepareStatement("INSERT INTO payments(order_id,method,amount,status) VALUES(?,'改签差额',?,'ADJUST')")) {
                        ps.setLong(1, data.orderId);
                        ps.setBigDecimal(2, diff);
                        ps.executeUpdate();
                    }
                }
                String diffText = diff.compareTo(BigDecimal.ZERO) > 0
                        ? "需补差价 " + MONEY.format(diff) + " 元，已模拟支付完成。"
                        : (diff.compareTo(BigDecimal.ZERO) < 0 ? "退还差额 " + MONEY.format(diff.abs()) + " 元。" : "无差价。");
                addNotice(conn, currentUser.id, "改签成功", "订单 " + data.orderNo + " 已改签，" + diffText);
                conn.commit();
                return "改签成功。\n" + diffText;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private OrderChangeData fetchOrderChangeData(Connection conn, long orderId) throws Exception {
        String sql = "SELECT o.id,o.order_no,o.status,o.total_amount,o.train_id,tr.origin_station,tr.dest_station,DATE(tr.depart_time) depart_date,"
                + " MIN(t.seat_type) seat_type FROM orders o JOIN trains tr ON tr.id=o.train_id JOIN tickets t ON t.order_id=o.id"
                + " WHERE o.id=? AND o.user_id=? GROUP BY o.id";
        OrderChangeData data;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            ps.setLong(2, currentUser.id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalStateException("订单不存在。");
                data = new OrderChangeData();
                data.orderId = rs.getLong("id");
                data.orderNo = rs.getString("order_no");
                data.status = rs.getString("status");
                data.amount = rs.getBigDecimal("total_amount");
                data.trainId = rs.getLong("train_id");
                data.origin = rs.getString("origin_station");
                data.dest = rs.getString("dest_station");
                data.departDate = rs.getString("depart_date");
                data.seatType = rs.getString("seat_type");
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT id,passenger_id,passenger_name,id_no FROM tickets WHERE order_id=? ORDER BY id")) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) data.passengers.add(new TicketPassenger(rs.getLong("id"), rs.getLong("passenger_id"), rs.getString("passenger_name"), rs.getString("id_no")));
            }
        }
        return data;
    }

    private void showPassengerDialog() {
        JPanel form = new JPanel(new GridBagLayout());
        JTextField name = new JTextField(18);
        JTextField idNo = new JTextField(18);
        JTextField phone = new JTextField(18);
        addFormRow(form, 0, "姓名", name);
        addFormRow(form, 1, "身份证号", idNo);
        addFormRow(form, 2, "手机号", phone);
        int ok = JOptionPane.showConfirmDialog(this, form, "添加乘车人", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        if (isBlank(name.getText()) || isBlank(idNo.getText()) || isBlank(phone.getText())) {
            JOptionPane.showMessageDialog(this, "请完整填写乘车人信息。");
            return;
        }
        try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement("INSERT INTO passengers(user_id,name,id_no,phone) VALUES(?,?,?,?)")) {
            ps.setLong(1, currentUser.id);
            ps.setString(2, name.getText().trim());
            ps.setString(3, idNo.getText().trim());
            ps.setString(4, phone.getText().trim());
            ps.executeUpdate();
            loadPassengers();
        } catch (Exception ex) {
            showError("添加乘车人失败", ex);
        }
    }

    private void deletePassenger() {
        int row = selectedModelRow(passengerTable);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "请选择乘车人。");
            return;
        }
        long id = ((Number) passengerModel.getValueAt(row, 0)).longValue();
        if (JOptionPane.showConfirmDialog(this, "确定删除该乘车人吗？") != JOptionPane.OK_OPTION) return;
        try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement("DELETE FROM passengers WHERE id=? AND user_id=?")) {
            ps.setLong(1, id);
            ps.setLong(2, currentUser.id);
            ps.executeUpdate();
            loadPassengers();
        } catch (Exception ex) {
            showError("删除乘车人失败。已产生订单的乘车人不能删除，可保留记录。", ex);
        }
    }

    private void loadPassengers() {
        if (passengerModel == null) return;
        passengerModel.setRowCount(0);
        for (Passenger p : fetchPassengers()) {
            passengerModel.addRow(new Object[]{p.id, p.name, maskId(p.idNo), p.phone, "已核验"});
        }
    }

    private List<Passenger> fetchPassengers() {
        List<Passenger> list = new ArrayList<>();
        if (currentUser == null) return list;
        try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement("SELECT id,name,id_no,phone FROM passengers WHERE user_id=? ORDER BY id DESC")) {
            ps.setLong(1, currentUser.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Passenger(rs.getLong("id"), rs.getString("name"), rs.getString("id_no"), rs.getString("phone")));
            }
        } catch (Exception ex) {
            showError("加载乘车人失败", ex);
        }
        return list;
    }

    private void loadNotices() {
        if (noticeModel == null) return;
        noticeModel.setRowCount(0);
        try (Connection conn = db.connect(); PreparedStatement ps = conn.prepareStatement("SELECT title,content,created_at FROM notifications WHERE user_id=? ORDER BY created_at DESC LIMIT 100")) {
            ps.setLong(1, currentUser.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    noticeModel.addRow(new Object[]{rs.getTimestamp("created_at").toLocalDateTime().format(DATE_TIME), rs.getString("title"), rs.getString("content")});
                }
            }
        } catch (Exception ex) {
            showError("加载通知失败", ex);
        }
    }

    private void releaseExpiredOrders() throws Exception {
        try (Connection conn = db.connect()) {
            List<Long> ids = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM orders WHERE status='PENDING_PAYMENT' AND pay_deadline < NOW()")) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) ids.add(rs.getLong(1));
                }
            }
            conn.setAutoCommit(false);
            try {
                for (Long id : ids) cancelOrder(conn, id, "支付超时");
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private void safeReleaseExpired() {
        if (!db.canConnect()) return;
        try {
            releaseExpiredOrders();
            if (orderModel != null) loadOrders();
        } catch (Exception ignored) {
        }
    }

    private void cancelOrder(Connection conn, long orderId, String reason) throws Exception {
        OrderState state = fetchOrderState(conn, orderId);
        try (PreparedStatement ps = conn.prepareStatement("UPDATE orders SET status='CANCELED' WHERE id=?")) {
            ps.setLong(1, orderId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE tickets SET status='CANCELED' WHERE order_id=?")) {
            ps.setLong(1, orderId);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE train_seats SET status='AVAILABLE', locked_until=NULL, order_id=NULL WHERE order_id=?")) {
            ps.setLong(1, orderId);
            ps.executeUpdate();
        }
        addNotice(conn, currentUser.id, "订单取消", "订单 " + state.orderNo + " 已取消，原因：" + reason + "。");
    }

    private OrderState fetchOrderState(Connection conn, long orderId) throws Exception {
        String sql = "SELECT o.order_no,o.status,o.total_amount,o.pay_deadline,tr.depart_time FROM orders o JOIN trains tr ON tr.id=o.train_id WHERE o.id=? AND o.user_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            ps.setLong(2, currentUser.id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalStateException("订单不存在。");
                return new OrderState(rs.getString("order_no"), rs.getString("status"), rs.getBigDecimal("total_amount"), rs.getTimestamp("pay_deadline"), rs.getTimestamp("depart_time"));
            }
        }
    }

    private void addNotice(Connection conn, long userId, String title, String content) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO notifications(user_id,title,content) VALUES(?,?,?)")) {
            ps.setLong(1, userId);
            ps.setString(2, title);
            ps.setString(3, content);
            ps.executeUpdate();
        }
    }

    private long selectedOrderId() {
        int row = selectedModelRow(orderTable);
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "请先选择订单。");
            return -1;
        }
        return ((Number) orderModel.getValueAt(row, 0)).longValue();
    }

    private int selectedModelRow(JTable table) {
        int row = table.getSelectedRow();
        return row < 0 ? -1 : table.convertRowIndexToModel(row);
    }

    private void addFormRow(JPanel form, int row, String label, Component input) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.anchor = GridBagConstraints.EAST;
        c.gridx = 0;
        c.gridy = row;
        form.add(new JLabel(label), c);
        c.gridx = 1;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(input, c);
    }

    private void showError(String title, Exception ex) {
        ex.printStackTrace();
        JOptionPane.showMessageDialog(this, title + "：\n" + ex.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String seatSummary(int left, BigDecimal price) {
        if (price == null) return "无";
        return left + " 张 / ￥" + MONEY.format(price);
    }

    private String formatDuration(Duration d) {
        long minutes = d.toMinutes();
        return (minutes / 60) + "小时" + (minutes % 60) + "分";
    }

    private String maskId(String id) {
        if (id == null || id.length() < 8) return id;
        return id.substring(0, 4) + "********" + id.substring(id.length() - 4);
    }

    private String statusText(String status) {
        Map<String, String> map = new HashMap<>();
        map.put("PENDING_PAYMENT", "待支付");
        map.put("PAID", "已出票");
        map.put("CANCELED", "已取消");
        map.put("REFUNDED", "已退票");
        map.put("CHANGED", "已改签");
        return map.getOrDefault(status, status);
    }

    private BigDecimal refundRate(LocalDateTime depart) {
        long hours = Duration.between(LocalDateTime.now(), depart).toHours();
        if (hours >= 15L * 24L) return new BigDecimal("0.00");
        if (hours >= 48) return new BigDecimal("0.05");
        if (hours >= 24) return new BigDecimal("0.10");
        return new BigDecimal("0.20");
    }

    private static class User {
        final long id;
        final String username;
        final String phone;

        User(long id, String username, String phone) {
            this.id = id;
            this.username = username;
            this.phone = phone;
        }
    }

    private static class Passenger {
        final long id;
        final String name;
        final String idNo;
        final String phone;

        Passenger(long id, String name, String idNo, String phone) {
            this.id = id;
            this.name = name;
            this.idNo = idNo;
            this.phone = phone;
        }
    }

    private static class Seat {
        final long id;
        final String seatType;
        final String carriage;
        final String seatNo;
        final BigDecimal price;

        Seat(long id, String seatType, String carriage, String seatNo, BigDecimal price) {
            this.id = id;
            this.seatType = seatType;
            this.carriage = carriage;
            this.seatNo = seatNo;
            this.price = price;
        }
    }

    private static class OrderState {
        final String orderNo;
        final String status;
        final BigDecimal amount;
        final Timestamp deadline;
        final Timestamp departTime;

        OrderState(String orderNo, String status, BigDecimal amount, Timestamp deadline, Timestamp departTime) {
            this.orderNo = orderNo;
            this.status = status;
            this.amount = amount;
            this.deadline = deadline;
            this.departTime = departTime;
        }
    }

    private static class OrderChangeData {
        long orderId;
        String orderNo;
        String status;
        BigDecimal amount;
        long trainId;
        String origin;
        String dest;
        String departDate;
        String seatType;
        final List<TicketPassenger> passengers = new ArrayList<>();
    }

    private static class TicketPassenger {
        final long ticketId;
        final long passengerId;
        final String name;
        final String idNo;

        TicketPassenger(long ticketId, long passengerId, String name, String idNo) {
            this.ticketId = ticketId;
            this.passengerId = passengerId;
            this.name = name;
            this.idNo = idNo;
        }
    }
}
