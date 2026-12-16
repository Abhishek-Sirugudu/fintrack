DO $$
DECLARE
    duplicate_username TEXT;
    duplicate_email TEXT;
BEGIN
    SELECT LOWER(username)
    INTO duplicate_username
    FROM fintrack_user
    GROUP BY LOWER(username)
    HAVING COUNT(*) > 1
    LIMIT 1;

    IF duplicate_username IS NOT NULL THEN
        RAISE EXCEPTION 'Cannot enforce case-insensitive unique username: duplicate username exists for "%"', duplicate_username;
    END IF;

    SELECT LOWER(email)
    INTO duplicate_email
    FROM fintrack_user
    GROUP BY LOWER(email)
    HAVING COUNT(*) > 1
    LIMIT 1;

    IF duplicate_email IS NOT NULL THEN
        RAISE EXCEPTION 'Cannot enforce case-insensitive unique email: duplicate email exists for "%"', duplicate_email;
    END IF;
END $$;

CREATE UNIQUE INDEX uq_fintrack_user_username_lower
    ON fintrack_user (LOWER(username));

CREATE UNIQUE INDEX uq_fintrack_user_email_lower
    ON fintrack_user (LOWER(email));
