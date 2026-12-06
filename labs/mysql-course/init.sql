CREATE DATABASE course_a;
USE course_a;
CREATE TABLE products(id INT PRIMARY KEY,name VARCHAR(80) NOT NULL,stock INT NOT NULL CHECK(stock>=0));
CREATE TABLE orders(id INT PRIMARY KEY,product_id INT NOT NULL,quantity INT NOT NULL CHECK(quantity>0),status VARCHAR(20) NOT NULL,FOREIGN KEY(product_id) REFERENCES products(id));
INSERT INTO products VALUES(1,'Pen',5),(2,'Bag',0),(3,'Book',2);
INSERT INTO orders VALUES(10,1,2,'PAID'),(11,1,5,'PENDING'),(12,3,3,'PAID');
CREATE USER 'course_a'@'%' IDENTIFIED BY 'course-reader-local-only';
GRANT SELECT ON course_a.* TO 'course_a'@'%';
CREATE DATABASE course_b;
USE course_b;
CREATE TABLE products(id INT PRIMARY KEY,name VARCHAR(80) NOT NULL,stock INT NOT NULL CHECK(stock>=0));
CREATE TABLE orders(id INT PRIMARY KEY,product_id INT NOT NULL,quantity INT NOT NULL CHECK(quantity>0),status VARCHAR(20) NOT NULL,FOREIGN KEY(product_id) REFERENCES products(id));
INSERT INTO products VALUES(1,'Pen',0),(2,'Bag',8),(3,'Book',0),(4,'Ink',1);
INSERT INTO orders VALUES(20,2,4,'PAID'),(21,2,4,'PENDING'),(22,4,7,'PAID'),(23,4,1,'PENDING');
CREATE USER 'course_b'@'%' IDENTIFIED BY 'course-reader-local-only';
GRANT SELECT ON course_b.* TO 'course_b'@'%';
CREATE DATABASE course_lab;
USE course_lab;
CREATE TABLE stock(id BIGINT PRIMARY KEY,category VARCHAR(20) NOT NULL,quantity INT NOT NULL CHECK(quantity>=0),INDEX idx_category_quantity(category,quantity)) ENGINE=InnoDB;
CREATE TABLE reservations(id BIGINT PRIMARY KEY,product_id BIGINT NOT NULL,quantity INT NOT NULL CHECK(quantity>0),FOREIGN KEY(product_id) REFERENCES stock(id)) ENGINE=InnoDB;
INSERT INTO stock VALUES(1,'A',5),(2,'A',5),(3,'B',2);
CREATE USER 'course_operator'@'%' IDENTIFIED BY 'course-operator-local-only';
GRANT SELECT,INSERT,UPDATE,DELETE ON course_lab.* TO 'course_operator'@'%';

CREATE DATABASE course_mutation;
USE course_mutation;
CREATE TABLE stock(id INT PRIMARY KEY,quantity INT NOT NULL CHECK(quantity>=0)) ENGINE=InnoDB;
CREATE USER 'course_mutator'@'%' IDENTIFIED BY 'course-mutator-local-only';
GRANT SELECT,INSERT,UPDATE,DELETE,CREATE,DROP,REFERENCES ON course_mutation.* TO 'course_mutator'@'%';
CREATE DATABASE course_jpa;
CREATE USER 'course_jpa'@'%' IDENTIFIED BY 'course-jpa-local-only';
GRANT SELECT,INSERT,UPDATE,DELETE,CREATE,DROP,ALTER,INDEX,REFERENCES ON course_jpa.* TO 'course_jpa'@'%';

USE course_lab;
CREATE TABLE load_stock(id INT PRIMARY KEY, quantity INT NOT NULL CHECK(quantity>=0)) ENGINE=InnoDB;

CREATE DATABASE course_commerce;
CREATE USER 'course_commerce'@'%' IDENTIFIED BY 'course-commerce-local-only';
GRANT SELECT,INSERT,UPDATE,DELETE,CREATE,ALTER,INDEX,REFERENCES ON course_commerce.* TO 'course_commerce'@'%';
