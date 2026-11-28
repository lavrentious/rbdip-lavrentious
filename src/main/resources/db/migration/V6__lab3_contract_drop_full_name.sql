UPDATE customers
SET first_name = split_part(full_name, ' ', 1),
    last_name = btrim(substr(full_name, length(split_part(full_name, ' ', 1)) + 1))
WHERE full_name IS NOT NULL
  AND (first_name IS NULL OR last_name IS NULL);

ALTER TABLE customers
    ALTER COLUMN first_name SET NOT NULL,
    ALTER COLUMN last_name SET NOT NULL,
    DROP COLUMN full_name;
