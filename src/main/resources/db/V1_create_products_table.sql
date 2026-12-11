CREATE TABLE products (
                          id           VARCHAR2(36)                NOT NULL,
                          name         VARCHAR2(120)               NOT NULL,
                          description  VARCHAR2(1000),
                          price        NUMBER(12, 2)               NOT NULL,
                          quantity     NUMBER(10)                  NOT NULL,
                          status       VARCHAR2(20)                NOT NULL,
                          created_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
                          updated_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
                          deleted_at   TIMESTAMP(6) WITH TIME ZONE,
                          version      NUMBER(19)   DEFAULT 0      NOT NULL,
                          CONSTRAINT pk_products PRIMARY KEY (id),
                          CONSTRAINT ck_products_price CHECK (price >= 0),
                          CONSTRAINT ck_products_quantity CHECK (quantity >= 0),
                          CONSTRAINT ck_products_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'DELETED'))
);