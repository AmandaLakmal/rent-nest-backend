-- Run once in MySQL Workbench as root. Change the password first,
-- and write the same one after DB_PASSWORD= in local.properties.
CREATE DATABASE IF NOT EXISTS rentnest      CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS rentnest_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'rentnest'@'localhost' IDENTIFIED BY 'CHANGE_THIS_PASSWORD';
GRANT ALL PRIVILEGES ON rentnest.*      TO 'rentnest'@'localhost';
GRANT ALL PRIVILEGES ON rentnest_test.* TO 'rentnest'@'localhost';
