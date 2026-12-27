CREATE TABLE purchase_request_number_counter (
    number_date DATE NOT NULL,
    current_value INT NOT NULL,
    PRIMARY KEY (number_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
