-- FurryGameHub 应用库 core.db 结构，SQLite 3
-- 版本 1.7.0599 / versionCode 603

CREATE TABLE apps(id INTEGER PRIMARY KEY, name TEXT, name_key TEXT, name_tw TEXT, name_en TEXT,
 pkg TEXT, version TEXT, code TEXT, size TEXT, category TEXT, cat_key TEXT, link TEXT, backup_link TEXT,
 backup_label TEXT, desc_zh TEXT, desc_tw TEXT, desc_en TEXT, icon TEXT, tagset INTEGER, platforms TEXT,
 reviewed INTEGER, rating_note TEXT, evidence TEXT, links_json TEXT, added_rank INTEGER, added_at TEXT,
 audit_vpn INTEGER, rnd INTEGER);

CREATE TABLE cat_count(cat TEXT PRIMARY KEY, n INTEGER);

CREATE TABLE icons(id INTEGER PRIMARY KEY, data BLOB);

CREATE TABLE stats(k TEXT PRIMARY KEY, v TEXT);

CREATE TABLE tag_count(tag TEXT PRIMARY KEY, n INTEGER);

CREATE TABLE tagsets(id INTEGER PRIMARY KEY, tags TEXT);

CREATE INDEX idx_cat ON apps(cat_key);

CREATE INDEX idx_name_key ON apps(name_key);

CREATE INDEX idx_reviewed ON apps(reviewed);

CREATE INDEX idx_rnd ON apps(rnd);

CREATE INDEX idx_tag ON apps(tagset);

