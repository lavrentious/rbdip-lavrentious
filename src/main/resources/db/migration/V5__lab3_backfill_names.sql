UPDATE customers
SET first_name = split_part(full_name, ' ', 1),
    last_name = btrim(substr(full_name, length(split_part(full_name, ' ', 1)) + 1))
WHERE full_name IS NOT NULL
  AND (first_name IS NULL OR last_name IS NULL);

ALTER TABLE customers
    ADD CONSTRAINT customers_name_key UNIQUE (first_name, last_name);

ALTER TABLE customers ALTER COLUMN full_name DROP NOT NULL;
