CREATE TABLE departments (
    department_id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    department_name VARCHAR(100) NOT NULL UNIQUE,
    description     TEXT,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE employees (
    employee_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    department_id     BIGINT REFERENCES departments (department_id),
    employee_code     VARCHAR(50)  NOT NULL UNIQUE,
    first_name        VARCHAR(100) NOT NULL,
    last_name         VARCHAR(100) NOT NULL,
    email             VARCHAR(255) NOT NULL UNIQUE CHECK (email = lower(email)),
    password_hash     VARCHAR(255) NOT NULL,
    profile_image_url TEXT,
    designation       VARCHAR(100),
    is_active         BOOLEAN NOT NULL DEFAULT TRUE,
    policy_checked BOOLEAN NOT NULL DEFAULT FALSE,
    last_login_at     TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_employees_department ON employees (department_id);

CREATE TABLE employee_roles (
    role_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    role_name   VARCHAR(50) NOT NULL UNIQUE,
    description TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE employee_role_mapping (
    mapping_id  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES employees (employee_id),
    role_id     BIGINT NOT NULL REFERENCES employee_roles (role_id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    assigned_by BIGINT REFERENCES employees (employee_id),
    UNIQUE (employee_id, role_id)
);
CREATE INDEX idx_role_mapping_role ON employee_role_mapping (role_id);
CREATE INDEX idx_role_mapping_assigned_by ON employee_role_mapping (assigned_by);

CREATE TABLE refresh_tokens (
    token_id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES employees (employee_id),
    token_hash  VARCHAR(128) NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_refresh_tokens_employee ON refresh_tokens (employee_id);

INSERT INTO employee_roles (role_name, description) VALUES
    ('ADMIN', 'System administrator'),
    ('EMPLOYEE', 'Regular employee');
