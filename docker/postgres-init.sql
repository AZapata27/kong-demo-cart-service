-- Runs once, when the Postgres volume is created. The app database (cart) comes from
-- POSTGRES_DB; cart_test is for ./mvnw verify on the host.
CREATE DATABASE cart_test OWNER cart;
