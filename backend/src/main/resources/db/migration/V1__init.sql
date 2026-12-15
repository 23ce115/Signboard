-- Signboard schema. Flyway owns the schema; Hibernate never changes it.

CREATE TABLE sites (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  business_name VARCHAR(200) NOT NULL,
  city          VARCHAR(120) NOT NULL,
  slug          VARCHAR(160) NOT NULL,
  status        ENUM('draft','published') NOT NULL DEFAULT 'draft',
  content       JSON NULL,      -- generated site: copy, facts, design, section order, photo order
  inputs        JSON NULL,      -- what the owner typed: links, notes
  created_at    TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  CONSTRAINT uq_sites_slug UNIQUE (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE sources (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  site_id     BIGINT NOT NULL,
  type        ENUM('link','note','file') NOT NULL,
  role        ENUM('menu','gallery','team') NULL,   -- only for files
  label       VARCHAR(500) NULL,                    -- URL, original file name, or "Owner notes"
  path        VARCHAR(500) NULL,                    -- stored file path, relative to the upload dir
  caption     VARCHAR(500) NULL,
  text        LONGTEXT NULL,                        -- text read from the source
  status      ENUM('ok','failed','pending') NOT NULL DEFAULT 'pending',
  created_at  TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_sources_site FOREIGN KEY (site_id) REFERENCES sites(id) ON DELETE CASCADE,
  INDEX idx_sources_site (site_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE conflicts (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  site_id        BIGINT NOT NULL,
  field          VARCHAR(100) NOT NULL,   -- e.g. phone, address, identity
  options        JSON NOT NULL,           -- [{ "value": "...", "sources": ["..."] }]
  resolved_value TEXT NULL,
  created_at     TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_conflicts_site FOREIGN KEY (site_id) REFERENCES sites(id) ON DELETE CASCADE,
  INDEX idx_conflicts_site (site_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
