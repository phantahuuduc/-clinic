# ADR-0003. Giao dịch là một cổng ra

Ca sử dụng cần quyết định đoạn nào là một giao dịch, nhưng lõi không được biết Spring. Cổng `UnitOfWork` có một việc: chạy một đoạn mã trong giao dịch. Bộ chuyển dùng `TransactionTemplate`, mức READ COMMITTED, tự thử lại tối đa 3 lần khi khóa chéo, mỗi lần nghỉ một khoảng ngẫu nhiên. Gọi lồng nhau thì dùng chung giao dịch ngoài.
