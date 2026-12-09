CREATE TABLE IF NOT EXISTS payments (
  id SERIAL PRIMARY KEY,
  amount numeric(10,2),
  status varchar(50)
);

INSERT INTO payments (id, amount, status) VALUES
(1, 100.00, 'OK'),
(2, 250.50, 'OK'),
(3, 19.99, 'FAILED'),
(4, 100.00, 'OK'),
(5, 250.50, 'OK'),
(6, 19.99, 'FAILED'),
(7, 100.00, 'OK'),
(8, 250.50, 'OK'),
(9, 19.99, 'FAILED'),
(10, 100.00, 'OK'),
(11, 250.50, 'OK'),
(12, 19.99, 'FAILED'),
(13, 100.00, 'OK'),
(14, 250.50, 'OK'),
(15, 19.99, 'FAILED')
ON CONFLICT (id) DO NOTHING;
