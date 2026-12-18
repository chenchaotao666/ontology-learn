-- 零售数仓示例
CREATE TABLE dim_customer (
    cust_sk BIGINT PRIMARY KEY COMMENT '客户代理键',
    cust_id VARCHAR(32) NOT NULL COMMENT '客户编号',
    cust_name VARCHAR(128) NOT NULL COMMENT '客户名称',
    gender_cd TINYINT COMMENT '性别编码 0=未知,1=男,2=女',
    region VARCHAR(64) COMMENT '所属区域',
    create_ts TIMESTAMP COMMENT '创建时间',
    update_ts TIMESTAMP COMMENT '更新时间'
) COMMENT='客户维度表';

CREATE TABLE dim_product (
    prod_sk BIGINT PRIMARY KEY COMMENT '商品代理键',
    prod_cd VARCHAR(32) NOT NULL COMMENT '商品编码',
    prod_name VARCHAR(256) NOT NULL COMMENT '商品名称',
    category VARCHAR(64) COMMENT '商品类目',
    price DECIMAL(12,2) COMMENT '标准售价'
) COMMENT='商品维度表';

CREATE TABLE fact_sales_order (
    order_sk BIGINT PRIMARY KEY COMMENT '订单代理键',
    cust_sk BIGINT NOT NULL COMMENT '客户代理键',
    prod_sk BIGINT NOT NULL COMMENT '商品代理键',
    order_amt DECIMAL(16,2) NOT NULL COMMENT '订单金额',
    order_qty INT NOT NULL COMMENT '订单数量',
    discount_amt DECIMAL(16,2) DEFAULT 0 COMMENT '优惠金额',
    order_status TINYINT NOT NULL COMMENT '订单状态 0=草稿,1=已支付,2=已发货,3=已取消',
    order_date DATE NOT NULL COMMENT '下单日期',
    is_del_flg TINYINT DEFAULT 0 COMMENT '删除标记',
    create_ts TIMESTAMP COMMENT '创建时间',
    CONSTRAINT fk_order_cust FOREIGN KEY (cust_sk) REFERENCES dim_customer(cust_sk),
    CONSTRAINT fk_order_prod FOREIGN KEY (prod_sk) REFERENCES dim_product(prod_sk)
) COMMENT='销售订单事实表';

CREATE TABLE dim_region_code (
    region_cd VARCHAR(16) NOT NULL,
    region_name VARCHAR(64) NOT NULL
) COMMENT='区域码表';

CREATE TABLE tmp_stage_load (
    load_id BIGINT,
    load_msg VARCHAR(255)
) COMMENT='临时加载表（应被过滤）';

INSERT INTO dim_customer (cust_sk, cust_id, cust_name, gender_cd, region) VALUES
(1001,'C001','张三',1,'华东'),(1002,'C002','李四',2,'华北'),(1003,'C003','王五',1,'华东');

INSERT INTO dim_product (prod_sk, prod_cd, prod_name, category, price) VALUES
(2001,'P001','机械键盘','数码外设',299.00),(2002,'P002','无线鼠标','数码外设',89.50);

INSERT INTO fact_sales_order (order_sk, cust_sk, prod_sk, order_amt, order_qty,
discount_amt, order_status, order_date, is_del_flg) VALUES
(9001,1001,2001,299.00,1,0.00,1,'2026-09-01',0),
(9002,1002,2002,179.00,2,0.00,2,'2026-09-02',0),
(9003,1003,2001,299.00,1,30.00,1,'2026-09-03',0);
