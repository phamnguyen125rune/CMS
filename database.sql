CREATE DATABASE IF NOT EXISTS cms
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE cms;

-- ============================================================
-- 1. ROLES
-- ============================================================
CREATE TABLE IF NOT EXISTS roles (
    role_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    role_name VARCHAR(60) NOT NULL UNIQUE,
    role_description VARCHAR(255),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 2. ACTIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS actions (
    action_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    action_name VARCHAR(30) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 3. APIS
-- ============================================================
CREATE TABLE IF NOT EXISTS apis (
    api_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    api_link VARCHAR(255) NOT NULL,
    api_description VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 4. PERMISSIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS permissions (
    permission_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    action_id INTEGER UNSIGNED NOT NULL,
    api_id INTEGER UNSIGNED NOT NULL,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED,
    CONSTRAINT uq_permission_action_api UNIQUE (action_id, api_id),
    CONSTRAINT fk_perm_action FOREIGN KEY (action_id) REFERENCES actions(action_id) ON DELETE CASCADE,
    CONSTRAINT fk_perm_api FOREIGN KEY (api_id) REFERENCES apis(api_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 5. ROLE_PERMISSION
-- ============================================================
CREATE TABLE IF NOT EXISTS role_permission (
    role_id INTEGER UNSIGNED NOT NULL,
    permission_id INTEGER UNSIGNED NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_rp_role FOREIGN KEY (role_id) REFERENCES roles(role_id) ON DELETE CASCADE,
    CONSTRAINT fk_rp_perm FOREIGN KEY (permission_id) REFERENCES permissions(permission_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 6. USERS
-- ============================================================
CREATE TABLE IF NOT EXISTS users (
    user_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    employee_code VARCHAR(50) UNIQUE,
    full_name VARCHAR(60) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    google_sub VARCHAR(255) UNIQUE,
    password_hash VARCHAR(255) NULL,
    avatar_url VARCHAR(255) DEFAULT '/images/default-avatar.png',
    phone_number VARCHAR(15) UNIQUE,
    date_of_birth DATE,
    gender ENUM('male', 'female', 'others') NOT NULL DEFAULT 'others',
    address VARCHAR(500),
    role_id INTEGER UNSIGNED NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_system BOOLEAN NOT NULL DEFAULT FALSE,
    failed_login_attempts INT NOT NULL DEFAULT 0,
    lock_count INT NOT NULL DEFAULT 0,
    locked_until DATETIME(6),
    deleted_at DATETIME(6),
    deleted_by INTEGER,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED,
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(role_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 7. REFRESH TOKENS
-- ============================================================
CREATE TABLE IF NOT EXISTS refresh_tokens (
    refresh_token_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id INTEGER UNSIGNED NOT NULL,
    token TEXT(65535) NOT NULL,
    expired_at DATETIME NOT NULL,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED,
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 8. AUDIT LOGS
-- ============================================================
CREATE TABLE IF NOT EXISTS audit_logs (
    log_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id INTEGER UNSIGNED,
    entity_type VARCHAR(255) NOT NULL,
    entity_id INTEGER NOT NULL,
    action VARCHAR(255) NOT NULL,
    old_value TEXT,
    new_value TEXT,
    created_at DATETIME(6),
    status_code INTEGER NOT NULL,
    INDEX idx_audit_created_at (created_at DESC),
    INDEX idx_audit_entity (entity_type, entity_id, created_at DESC),
    INDEX idx_audit_user (user_id, created_at DESC),
    INDEX idx_audit_status (status_code, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 9. MEDIA LIBRARY
-- ============================================================
CREATE TABLE IF NOT EXISTS media (
    media_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(500) NOT NULL,
    upload_file VARCHAR(255),
    file_path TEXT NOT NULL,
    mime_type VARCHAR(255) NOT NULL,
    file_type VARCHAR(20) NOT NULL,
    file_size BIGINT UNSIGNED NOT NULL,
    updated_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    uploaded_at DATETIME(6),
    uploaded_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 10. POST CATEGORIES
-- ============================================================
CREATE TABLE IF NOT EXISTS post_categories (
    category_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(60) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 11. POSTS
-- ============================================================
CREATE TABLE IF NOT EXISTS posts (
    post_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    summary TEXT(65535),
    content LONGTEXT,
    meta_title VARCHAR(255),
    meta_description VARCHAR(320),
    canonical_url VARCHAR(255),
    is_indexable BOOLEAN NOT NULL DEFAULT TRUE,
    is_followable BOOLEAN NOT NULL DEFAULT TRUE,
    og_title VARCHAR(255),
    og_description VARCHAR(320),
    og_image_id INTEGER UNSIGNED,
    featured_media_id INTEGER UNSIGNED,
    withdraw_reason TEXT,
    status ENUM('draft', 'pending', 'approved', 'rejected', 'published', 'unpublished', 'deleted') NOT NULL,
    allow_comments BOOLEAN NOT NULL DEFAULT TRUE,
    category_id INTEGER UNSIGNED NOT NULL,
    published_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    created_by INTEGER UNSIGNED NOT NULL,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED,
    CONSTRAINT fk_post_category FOREIGN KEY (category_id) REFERENCES post_categories(category_id) ON DELETE RESTRICT,
    CONSTRAINT fk_post_og_image FOREIGN KEY (og_image_id) REFERENCES media(media_id) ON DELETE SET NULL,
    CONSTRAINT fk_post_featured_media FOREIGN KEY (featured_media_id) REFERENCES media(media_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 12. POST REVIEWS
-- ============================================================
CREATE TABLE IF NOT EXISTS post_reviews (
    review_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    post_id INTEGER UNSIGNED NOT NULL,
    reviewer_id INTEGER UNSIGNED,
    action ENUM('pending', 'approved', 'rejected') NOT NULL,
    comment TEXT(65535),
    created_at DATETIME(6),
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED,
    CONSTRAINT fk_review_post FOREIGN KEY (post_id) REFERENCES posts(post_id) ON DELETE CASCADE,
    CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(user_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 13. TAGS
-- ============================================================
CREATE TABLE IF NOT EXISTS tags (
    tag_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tag_name VARCHAR(60) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 14. POST_TAG
-- ============================================================
CREATE TABLE IF NOT EXISTS post_tag (
    tag_id INTEGER UNSIGNED NOT NULL,
    post_id INTEGER UNSIGNED NOT NULL,
    PRIMARY KEY (tag_id, post_id),
    CONSTRAINT fk_post_tag_tag FOREIGN KEY (tag_id) REFERENCES tags(tag_id) ON DELETE CASCADE,
    CONSTRAINT fk_post_tag_post FOREIGN KEY (post_id) REFERENCES posts(post_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 15. POST_MEDIA
-- ============================================================
CREATE TABLE IF NOT EXISTS post_media (
    post_id INTEGER UNSIGNED NOT NULL,
    media_id INTEGER UNSIGNED NOT NULL,
    display_order TINYINT NOT NULL,
    PRIMARY KEY (post_id, media_id),
    CONSTRAINT fk_post_media_post FOREIGN KEY (post_id) REFERENCES posts(post_id) ON DELETE CASCADE,
    CONSTRAINT fk_post_media_media FOREIGN KEY (media_id) REFERENCES media(media_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 16. FORM CATEGORIES
-- ============================================================
CREATE TABLE IF NOT EXISTS form_categories (
    form_category_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(255) NOT NULL,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 17. FORM DETAILS
-- ============================================================
CREATE TABLE IF NOT EXISTS form_details (
    form_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    form_code VARCHAR(50) NOT NULL UNIQUE,
    full_name VARCHAR(60) NOT NULL,
    email VARCHAR(255) NOT NULL,
    phone_number VARCHAR(15) NOT NULL,
    company VARCHAR(255),
    form_category_id INTEGER UNSIGNED NOT NULL,
    message TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'NEW',
    reply_message TEXT,
    gmail_message_id VARCHAR(255),
    gmail_thread_id VARCHAR(255),
    replied_at DATETIME(6),
    created_at DATETIME(6),
    CONSTRAINT fk_form_category FOREIGN KEY (form_category_id) REFERENCES form_categories(form_category_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 18. GENERAL INFO
-- ============================================================
CREATE TABLE IF NOT EXISTS general_info (
    general_info_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    logo VARCHAR(255) NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    website_name VARCHAR(60),
    website_description TEXT(65535),
    email VARCHAR(255),
    company_phone_number VARCHAR(255),
    address VARCHAR(500),
    working_hours VARCHAR(255),
    map_embed_url TEXT(65535),
    facebook_link VARCHAR(255),
    twitter_link VARCHAR(255),
    instagram_link VARCHAR(255),
    linkedin_link VARCHAR(255),
    youtube_link VARCHAR(255),
    zalo_link VARCHAR(255),
    footer_links TEXT(65535),
    show_topbar BOOLEAN NOT NULL DEFAULT TRUE,
    topbar_announcement_text VARCHAR(255),
    topbar_announcement_url VARCHAR(255),
    header_cta_text VARCHAR(100),
    header_cta_url VARCHAR(255),
    show_header_search BOOLEAN NOT NULL DEFAULT TRUE,
    show_theme_toggle BOOLEAN NOT NULL DEFAULT TRUE,
    show_language_switch BOOLEAN NOT NULL DEFAULT TRUE,
    footer_copyright VARCHAR(255),
    show_newsletter BOOLEAN NOT NULL DEFAULT TRUE,
    newsletter_title VARCHAR(255),
    newsletter_desc VARCHAR(255),
    footer_columns_json JSON,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 19. MENU
-- ============================================================
CREATE TABLE IF NOT EXISTS menu (
    menu_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    parent_id INTEGER UNSIGNED,
    title VARCHAR(255) NOT NULL,
    url VARCHAR(500) NOT NULL,
    display_order INTEGER NOT NULL,
    level INTEGER NOT NULL,
    visible BOOLEAN NOT NULL,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 20. COMMENTS
-- ============================================================
CREATE TABLE IF NOT EXISTS comments (
    comment_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    post_id INTEGER UNSIGNED NOT NULL,
    parent_id INTEGER UNSIGNED DEFAULT NULL,
    comment_text TEXT NOT NULL,
    image_url VARCHAR(500),
    status ENUM('pending', 'approved', 'rejected', 'spam') NOT NULL DEFAULT 'pending',
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED NOT NULL,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 21. OAUTH LOGIN TICKETS
-- ============================================================
CREATE TABLE IF NOT EXISTS oauth_login_tickets (
    ticket_hash CHAR(64) NOT NULL PRIMARY KEY,
    user_id INTEGER UNSIGNED NOT NULL,
    expired_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_oauth_login_ticket_user
        FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 22. COLLABORATORS & COLLABORATOR SETTINGS
-- ============================================================
CREATE TABLE IF NOT EXISTS collaborator (
    collab_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    collab_name VARCHAR(255) NOT NULL,
    description VARCHAR(500) NOT NULL,
    position INTEGER NOT NULL,
    company_image VARCHAR(500) NOT NULL,
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT UNSIGNED,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by BIGINT UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS collaborator_settings (
    setting_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    columns_per_row INT NOT NULL DEFAULT 3,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by BIGINT UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 23. BANNERS
-- ============================================================
CREATE TABLE IF NOT EXISTS banners (
    banner_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    highlight_text VARCHAR(255),
    subtitle VARCHAR(255),
    description TEXT,
    image_url VARCHAR(500) NOT NULL,
    mobile_image_url VARCHAR(500),
    primary_btn_text VARCHAR(100),
    primary_btn_url VARCHAR(255),
    secondary_btn_text VARCHAR(100),
    secondary_btn_url VARCHAR(255),
    stats_json JSON,
    floating_badge_text VARCHAR(255),
    position VARCHAR(50) NOT NULL DEFAULT 'HOME_HERO',
    display_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 24. PROJECT CATEGORIES
-- ============================================================
CREATE TABLE IF NOT EXISTS project_categories (
    category_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(100) NOT NULL,
    slug VARCHAR(150) NOT NULL UNIQUE,
    description VARCHAR(500),
    display_order INT NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6),
    created_by BIGINT UNSIGNED,
    updated_at DATETIME(6),
    updated_by BIGINT UNSIGNED,
    INDEX idx_project_categories_active_order (is_active, display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- 25. PROJECTS
-- ============================================================
CREATE TABLE IF NOT EXISTS projects (
    project_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    slug VARCHAR(255) NOT NULL UNIQUE,
    client_name VARCHAR(200),
    category_id BIGINT UNSIGNED NULL,
    category VARCHAR(100) NOT NULL,
    year VARCHAR(20),
    hero_image_url VARCHAR(1000),
    summary TEXT,
    content_json LONGTEXT,
    is_featured BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6),
    created_by BIGINT UNSIGNED,
    updated_at DATETIME(6),
    updated_by BIGINT UNSIGNED,
    INDEX idx_projects_active_featured_order (is_active, is_featured, display_order),
    INDEX idx_projects_active_category_order (is_active, category, display_order),
    INDEX idx_projects_category_id (category_id),
    CONSTRAINT fk_projects_category
        FOREIGN KEY (category_id) REFERENCES project_categories(category_id)
        ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- SEED DATA: ROLES, ACTIONS, APIS, PERMISSIONS
-- ============================================================
SET @OLD_SQL_MODE = @@SESSION.sql_mode;
SET SESSION sql_mode = CONCAT(@@SESSION.sql_mode, ',NO_AUTO_VALUE_ON_ZERO');
INSERT IGNORE INTO roles (role_id, role_name, role_description, is_system)
VALUES (0, 'DEFAULT_ROLE', 'Role không có quyền gì đặc biệt', 1);
SET SESSION sql_mode = @OLD_SQL_MODE;

INSERT IGNORE INTO roles (role_name, role_description, is_system)
VALUES
    ('Admin', 'Toàn quyền hệ thống', 1),
    ('User', 'Người dùng thông thường, chỉ truy cập chức năng được cấp', 0),
    ('Customer', 'Khách hàng, có quyền truy cập và sử dụng các chức năng dành riêng cho khách hàng', 0);

INSERT IGNORE INTO actions (action_name)
VALUES ('VIEW'), ('CREATE'), ('UPDATE'), ('DELETE');

INSERT IGNORE INTO apis (api_link, api_description)
VALUES
    ('user', 'Màn hình Quản lý Người dùng'),
    ('role', 'Màn hình Quản lý Nhóm người dùng'),
    ('permission', 'Màn hình Quản lý Phân Quyền'),
    ('post', 'Màn hình Quản lý Bài viết'),
    ('category', 'Màn hình Quản lý Danh mục'),
    ('media', 'Màn hình Quản lý Media'),
    ('contact', 'Màn hình Quản lý Liên hệ'),
    ('global', 'Màn hình Quản lý Thông tin chung'),
    ('logs', 'Màn hình Quản lý Nhật Ký'),
    ('tag', 'Màn hình Quản lý Thẻ'),
    ('menu', 'Màn hình Quản lý Menu'),
    ('collaborator', 'Màn hình Quản lý Đối tác'),
    ('form', 'Màn hình Quản lý Biểu mẫu'),
    ('banner', 'Màn hình Quản lý Banner'),
    ('post-review', 'Màn hình Quản lý Kiểm duyệt'),
    ('partner', 'Màn hình Quản lý Đối tác'),
    ('project', 'Màn hình Quản lý Dự án');

INSERT IGNORE INTO permissions (action_id, api_id)
VALUES
    (1, 1), (1, 2), (1, 3), (1, 4), (1, 5), (1, 6), (1, 7), (1, 8), (1, 9),
    (2, 1), (2, 2), (2, 4), (2, 5), (2, 6), (2, 7),
    (3, 1), (3, 2), (3, 3), (3, 4), (3, 5), (3, 6), (3, 7), (3, 8),
    (4, 1), (4, 2), (4, 4), (4, 5), (4, 6), (4, 7),
    (1, 10), (2, 10), (3, 10), (4, 10),
    (1, 11), (2, 11), (3, 11), (4, 11),
    (1, 12), (2, 12), (3, 12), (4, 12),
    (1, 13), (2, 13), (3, 13), (4, 13),
    (1, 14), (2, 14), (3, 14), (4, 14),
    (1, 15), (2, 15), (3, 15), (4, 15),
    (1, 16), (2, 16), (3, 16), (4, 16),
    (1, 17), (2, 17), (3, 17), (4, 17);

INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM roles r
CROSS JOIN permissions p
WHERE r.role_name = 'Admin';

-- ============================================================
-- SEED DATA: CATEGORIES, TAGS, FORMS, GENERAL INFO, MENU, COLLABORATORS, BANNERS
-- ============================================================
INSERT IGNORE INTO post_categories (category_name, slug)
VALUES
    ('Tuyển dụng', 'tuyen-dung'),
    ('Phát triển phần mềm', 'phat-trien-phan-mem'),
    ('Trí tuệ nhân tạo', 'tri-tue-nhan-tao'),
    ('Điện toán đám mây', 'dien-toan-dam-may'),
    ('An ninh mạng', 'an-ninh-mang'),
    ('IoT', 'iot'),
    ('Chuyển đổi số', 'chuyen-doi-so'),
    ('Xu hướng công nghệ', 'xu-huong-cong-nghe'),
    ('Khác', 'khac');

INSERT IGNORE INTO tags (tag_name, slug)
VALUES
    ('AI', 'ai'),
    ('Machine Learning', 'machine-learning'),
    ('Cloud Computing', 'cloud-computing'),
    ('Cybersecurity', 'cybersecurity'),
    ('IoT', 'iot'),
    ('Web Development', 'web-development'),
    ('Software Architecture', 'software-architecture'),
    ('DevOps', 'devops'),
    ('Database', 'database'),
    ('Digital Transformation', 'digital-transformation'),
    ('Other', 'other');

INSERT IGNORE INTO form_categories (category_name)
VALUES
    ('Tư vấn giải pháp công nghệ'),
    ('Phát triển phần mềm'),
    ('Chuyển đổi số'),
    ('Trí tuệ nhân tạo và Machine Learning'),
    ('IoT và hệ thống nhúng'),
    ('Hợp tác và liên hệ doanh nghiệp'),
    ('Khác');

INSERT IGNORE INTO general_info (
    logo, company_name, website_name, website_description, email,
    facebook_link, twitter_link, instagram_link, linkedin_link, youtube_link, zalo_link,
    company_phone_number, address, working_hours, map_embed_url, footer_links, created_at
)
VALUES (
    'default-logo.png', 'CMS Technology', 'CMS Portal', 'Công ty giải pháp công nghệ hàng đầu Việt Nam.',
    'info@cms.vn', 'https://facebook.com/', 'https://twitter.com/', 'https://instagram.com/', 'https://linkedin.com/',
    'https://youtube.com/', 'https://zalo.me/', '+84 28 3456 7890', 'Tầng 12, 141 Lê Duẩn, Q.1, TP.HCM',
    'Thứ 2 - Thứ 6: 08:00 - 17:30', 'https://www.google.com/maps/embed?pb=', 'Chính sách bảo mật, Điều khoản sử dụng', NOW(6)
);

INSERT IGNORE INTO menu (parent_id, title, url, display_order, level, visible)
VALUES
    (NULL, 'Giới thiệu', '/gioi-thieu', 2, 1, 1),
    (NULL, 'Bài viết', '/bai-viet', 3, 1, 1),
    (3, 'Tin tức công ty', '/bai-viet?danh-muc=tin-tuc', 2, 2, 1),
    (NULL, 'Dự án', '/du-an', 4, 1, 1),
    (NULL, 'Khách hàng', '/khach-hang', 5, 1, 1),
    (NULL, 'Tuyển dụng', '/tuyen-dung', 6, 1, 1),
    (NULL, 'Liên hệ', '/lien-he', 7, 1, 1),
    (3, 'Kiến thức chuyên ngành', '/bai-viet?danh-muc=kien-thuc', 1, 2, 1),
    (5, 'Dự án nổi bật', '/du-an?loai=noi-bat', 2, 2, 1),
    (5, 'Đã hoàn thành', '/du-an?loai=hoan-thanh', 1, 2, 1),
    (NULL, 'Trang chủ', '/', 1, 1, 1);

INSERT IGNORE INTO collaborator_settings (columns_per_row, updated_by)
SELECT 3, NULL
WHERE NOT EXISTS (SELECT 1 FROM collaborator_settings);

INSERT IGNORE INTO collaborator (collab_name, description, position, company_image, visible, created_at, created_by)
VALUES
    ('Amazon', 'Amazon là một trong những tập đoàn công nghệ và thương mại điện tử lớn trên thế giới, hoạt động trong nhiều lĩnh vực như thương mại điện tử, điện toán đám mây và dịch vụ số.', 1, '/api/v1/media/11/view', 1, '2026-09-11 11:38:15', 1),
    ('Google', 'Google là tập đoàn công nghệ nổi tiếng với các sản phẩm và dịch vụ Internet như Search, Google Cloud, Android và nhiều giải pháp công nghệ khác.', 2, '/api/v1/media/12/view', 1, '2026-09-11 11:38:36', 1),
    ('Microsoft', 'Microsoft là tập đoàn công nghệ toàn cầu cung cấp các sản phẩm và nền tảng như Windows, Microsoft 365, Azure và các giải pháp dành cho doanh nghiệp.', 3, '/api/v1/media/13/view', 1, '2026-09-11 11:38:55', 1),
    ('IBM', 'IBM là tập đoàn công nghệ lâu đời, cung cấp các giải pháp phần mềm, hạ tầng, điện toán đám mây, AI và dịch vụ tư vấn cho doanh nghiệp.', 4, '/api/v1/media/14/view', 1, '2026-09-11 11:39:16', 1),
    ('Cisco', 'Cisco là công ty công nghệ chuyên về mạng, bảo mật, khả năng quan sát hệ thống và các giải pháp cộng tác.', 5, '/api/v1/media/15/view', 1, '2026-09-11 11:39:36', 1),
    ('Tesla', 'Tesla là công ty công nghệ tập trung vào xe điện, năng lượng mặt trời và các hệ thống lưu trữ năng lượng.', 6, '/api/v1/media/16/view', 1, '2026-09-11 11:39:53', 1),
    ('Samsung', 'Samsung Electronics là tập đoàn công nghệ lớn của Hàn Quốc, hoạt động trong các lĩnh vực điện tử tiêu dùng, thiết bị di động, bán dẫn và giải pháp công nghệ.', 7, '/api/v1/media/17/view', 1, '2026-09-11 11:40:10', 1),
    ('React', 'React là thư viện JavaScript mã nguồn mở được sử dụng để xây dựng giao diện người dùng và ứng dụng web.', 8, '/api/v1/media/18/view', 1, '2026-09-11 11:40:42', 1);

INSERT INTO banners (
    title, highlight_text, subtitle, description, image_url,
    primary_btn_text, primary_btn_url, secondary_btn_text, secondary_btn_url,
    stats_json, floating_badge_text, position, display_order, is_active, created_at
)
SELECT
    'Kiến tạo tương lai số', 'cho doanh nghiệp của bạn', 'Đã phục vụ 500+ doanh nghiệp trên toàn quốc',
    'CMS cung cấp giải pháp công nghệ toàn diện — từ phát triển phần mềm đến chuyển đổi số — giúp doanh nghiệp tăng trưởng bền vững trong kỷ nguyên số.',
    'https://images.unsplash.com/photo-1551288049-bebda4e38f71?w=560&h=420&fit=crop&auto=format',
    'Tư vấn miễn phí', '/lien-he', 'Xem dự án', '/du-an',
    '[{"num": "500+", "label": "Khách hàng"}, {"num": "200+", "label": "Dự án hoàn thành"}, {"num": "10+", "label": "Năm kinh nghiệm"}]',
    'Đã phục vụ 500+ doanh nghiệp', 'HOME_HERO', 0, TRUE, NOW(6)
WHERE NOT EXISTS (SELECT 1 FROM banners);

-- ============================================================
-- SEED DATA: DEFAULT ADMIN ACCOUNT (123456)
-- ============================================================
INSERT IGNORE INTO users (
    employee_code, full_name, email, phone_number, password_hash,
    role_id, is_active, is_system, gender
)
SELECT
    'EMP0000', 'Admin System', 'cms@gmail.com', '123456789',
    '$2a$10$YmWtS/vR2JevDLCYGdI.I.nbgvAsO2XCNAeFwLPpYadkDFU1cp782',
    r.role_id, TRUE, TRUE, 'others'
FROM roles r
WHERE r.role_name = 'Admin';


-- ============================================================
-- BỔ SUNG LỌC SPAM, KIỂM DUYỆT BÌNH LUẬN & THỐNG KÊ GA4
-- ============================================================

CREATE TABLE IF NOT EXISTS banned_keywords (
    id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    keyword VARCHAR(100) NOT NULL UNIQUE,
    match_type ENUM('EXACT', 'CONTAINS') NOT NULL DEFAULT 'CONTAINS',
    action ENUM('AUTO_SPAM', 'BLOCK', 'MASK') NOT NULL DEFAULT 'AUTO_SPAM',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE comments
    ADD COLUMN moderated_by INTEGER UNSIGNED NULL,
    ADD COLUMN moderated_at DATETIME(6) NULL,
    ADD COLUMN reject_reason TEXT NULL;

CREATE INDEX idx_comments_post_status_created ON comments (post_id, status, created_at);
CREATE INDEX idx_comments_status_created ON comments (status, created_at);

INSERT IGNORE INTO apis (api_link, api_description)
VALUES ('analytics', 'Màn hình Thống kê truy cập');

INSERT IGNORE INTO permissions (action_id, api_id)
SELECT 1, api_id FROM apis WHERE api_link = 'analytics';

INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT 1, p.permission_id
FROM permissions p
JOIN apis a ON p.api_id = a.api_id
WHERE a.api_link = 'analytics' AND p.action_id = 1;

-- ============================================================
-- LEGAL PAGES
-- ============================================================
CREATE TABLE IF NOT EXISTS privacy_policy_page (
    privacy_policy_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    content_json JSON NOT NULL,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS terms_of_use_page (
    terms_of_use_id INTEGER UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    content_json JSON NOT NULL,
    created_at DATETIME(6),
    created_by INTEGER UNSIGNED,
    updated_at DATETIME(6),
    updated_by INTEGER UNSIGNED
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO apis (api_link, api_description)
SELECT 'privacy-policy', 'Màn hình Quản lý Chính sách bảo mật'
WHERE NOT EXISTS (SELECT 1 FROM apis WHERE api_link = 'privacy-policy');

INSERT INTO apis (api_link, api_description)
SELECT 'terms-of-use', 'Màn hình Quản lý Điều khoản sử dụng'
WHERE NOT EXISTS (SELECT 1 FROM apis WHERE api_link = 'terms-of-use');

INSERT IGNORE INTO permissions (action_id, api_id)
SELECT a.action_id, api.api_id
FROM actions a
CROSS JOIN apis api
WHERE api.api_link IN ('privacy-policy', 'terms-of-use')
  AND a.action_name IN ('VIEW', 'CREATE', 'UPDATE', 'DELETE');

INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM roles r
JOIN permissions p ON p.permission_id IS NOT NULL
JOIN apis api ON api.api_id = p.api_id
JOIN actions a ON a.action_id = p.action_id
WHERE r.role_name = 'Admin'
  AND api.api_link IN ('privacy-policy', 'terms-of-use')
  AND a.action_name IN ('VIEW', 'CREATE', 'UPDATE', 'DELETE');

INSERT INTO privacy_policy_page (content_json, created_at, created_by)
SELECT JSON_OBJECT(
    'kind', 'privacy',
    'hero', JSON_OBJECT(
        'eyebrow', 'Quyền riêng tư của bạn',
        'title', 'Chính sách bảo mật',
        'description', 'CMS cam kết tôn trọng quyền riêng tư và bảo vệ thông tin của bạn trong quá trình truy cập website và sử dụng dịch vụ.',
        'lastUpdated', '16/12/2026'
    ),
    'content', JSON_OBJECT('eyebrow', 'Nội dung chính sách', 'title', 'Các điều khoản bảo mật'),
    'valuesSettings', JSON_OBJECT(
        'badge', 'Cam kết bảo mật',
        'title', 'Cam kết bảo vệ quyền riêng tư',
        'description', 'CMS tôn trọng quyền riêng tư và bảo vệ thông tin của bạn trong quá trình sử dụng dịch vụ.',
        'bgStyle', 'background',
        'columns', 3,
        'displayOrder', -1,
        'isActive', TRUE
    ),
    'values', JSON_ARRAY(
        JSON_OBJECT('id', 'transparency', 'icon', 'Database', 'iconColor', '#2563EB', 'title', 'Minh bạch dữ liệu', 'description', 'Thông tin được thu thập và sử dụng theo các mục đích được nêu trong chính sách.', 'displayOrder', 0, 'isActive', TRUE),
        JSON_OBJECT('id', 'protection', 'icon', 'LockKeyhole', 'iconColor', '#16A34A', 'title', 'Bảo vệ thông tin', 'description', 'Áp dụng biện pháp phù hợp để hạn chế truy cập và sử dụng dữ liệu trái phép.', 'displayOrder', 1, 'isActive', TRUE),
        JSON_OBJECT('id', 'privacy', 'icon', 'UserCheck', 'iconColor', '#7C3AED', 'title', 'Tôn trọng quyền riêng tư', 'description', 'Tiếp nhận yêu cầu của người dùng liên quan đến thông tin cá nhân.', 'displayOrder', 2, 'isActive', TRUE)
    ),
    'sections', JSON_ARRAY(
        JSON_OBJECT('id', 'scope', 'title', '1. Giới thiệu', 'summary', 'Phạm vi áp dụng của Chính sách bảo mật.', 'content', JSON_ARRAY('CMS tôn trọng quyền riêng tư và cam kết bảo vệ thông tin cá nhân của khách hàng, đối tác và người truy cập website.'), 'displayOrder', 0, 'isActive', TRUE)
    ),
    'footer', JSON_OBJECT('title', 'Bạn có câu hỏi về quyền riêng tư?', 'description', 'Hãy liên hệ với CMS để gửi câu hỏi hoặc yêu cầu liên quan đến thông tin cá nhân của bạn.', 'email', 'privacy@your-domain.com'),
    'seo', JSON_OBJECT('title', 'Chính sách bảo mật | CMS', 'description', 'Chính sách bảo mật và quyền riêng tư của CMS.', 'keywords', 'chính sách bảo mật, quyền riêng tư, CMS', 'ogImageUrl', '')
), CURRENT_TIMESTAMP(6), 1
WHERE NOT EXISTS (SELECT 1 FROM privacy_policy_page);

INSERT INTO terms_of_use_page (content_json, created_at, created_by)
SELECT JSON_OBJECT(
    'kind', 'terms',
    'hero', JSON_OBJECT(
        'eyebrow', 'Quy định sử dụng',
        'title', 'Điều khoản sử dụng',
        'description', 'Vui lòng đọc kỹ các điều khoản dưới đây trước khi truy cập website và sử dụng dịch vụ của CMS.',
        'lastUpdated', '21/12/2026'
    ),
    'content', JSON_OBJECT('eyebrow', 'Nội dung điều khoản', 'title', 'Các quy định chung'),
    'valuesSettings', JSON_OBJECT(
        'badge', 'Nguyên tắc sử dụng',
        'title', 'Sử dụng dịch vụ minh bạch và an toàn',
        'description', 'Các nguyên tắc cốt lõi khi bạn tương tác với website và dịch vụ CMS.',
        'bgStyle', 'background',
        'columns', 3,
        'displayOrder', -1,
        'isActive', TRUE
    ),
    'values', JSON_ARRAY(
        JSON_OBJECT('id', 'transparent-use', 'icon', 'Scale', 'iconColor', '#2563EB', 'title', 'Sử dụng minh bạch', 'description', 'Quy định rõ ràng về quyền lợi, trách nhiệm của người dùng và CMS.', 'displayOrder', 0, 'isActive', TRUE),
        JSON_OBJECT('id', 'intellectual-property', 'icon', 'Copyright', 'iconColor', '#7C3AED', 'title', 'Sở hữu trí tuệ', 'description', 'Tôn trọng và bảo vệ bản quyền nội dung, thương hiệu và tài nguyên số.', 'displayOrder', 1, 'isActive', TRUE),
        JSON_OBJECT('id', 'system-safety', 'icon', 'AlertCircle', 'iconColor', '#16A34A', 'title', 'An toàn hệ thống', 'description', 'Đảm bảo môi trường truy cập lành mạnh, tuân thủ quy định pháp luật.', 'displayOrder', 2, 'isActive', TRUE)
    ),
    'sections', JSON_ARRAY(
        JSON_OBJECT('id', 'acceptance', 'title', '1. Chấp nhận điều khoản', 'summary', 'Phạm vi áp dụng và sự đồng thuận khi truy cập dịch vụ.', 'content', JSON_ARRAY('Khi truy cập website hoặc sử dụng bất kỳ sản phẩm, dịch vụ nào của CMS, bạn xác nhận rằng mình đã đọc, hiểu và đồng ý bị ràng buộc bởi các Điều khoản sử dụng này.'), 'displayOrder', 0, 'isActive', TRUE)
    ),
    'footer', JSON_OBJECT('title', 'Bạn có câu hỏi về điều khoản sử dụng?', 'description', 'Hãy liên hệ với CMS để được giải đáp chi tiết về các quy định và quyền lợi khi sử dụng dịch vụ.', 'email', 'support@your-domain.com'),
    'seo', JSON_OBJECT('title', 'Điều khoản sử dụng | CMS', 'description', 'Các điều khoản sử dụng website và dịch vụ của CMS.', 'keywords', 'điều khoản sử dụng, điều khoản dịch vụ, CMS', 'ogImageUrl', '')
), CURRENT_TIMESTAMP(6), 1
WHERE NOT EXISTS (SELECT 1 FROM terms_of_use_page);
