-- Guest contributions have no user. Keep both existing foreign keys and delete rules.
ALTER TABLE wiki_entries MODIFY COLUMN created_by_user_id INT NULL DEFAULT NULL;
ALTER TABLE map_poi MODIFY COLUMN created_by INT NULL DEFAULT NULL;
