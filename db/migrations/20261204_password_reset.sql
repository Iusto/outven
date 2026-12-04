-- Run with SQL*Plus as the Outven schema owner.
DECLARE
    existing_table NUMBER;
BEGIN
    SELECT COUNT(*) INTO existing_table FROM user_tables WHERE table_name = 'OUTVEN_PASSWORD_RESET';
    IF existing_table = 0 THEN
        EXECUTE IMMEDIATE 'CREATE TABLE outven_password_reset (
            member_id VARCHAR2(255) PRIMARY KEY REFERENCES member(memberid) ON DELETE CASCADE,
            token_digest VARCHAR2(64 CHAR) NOT NULL,
            expires_at TIMESTAMP NOT NULL
        )';
    END IF;
END;
/
