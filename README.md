# 高铁订票系统

一个基于 Java Swing + MySQL 的本地桌面版高铁订票系统，功能参考 12306 的核心订票流程。

## 主要功能

- 首次启动配置 MySQL，并自动建库、建表、导入示例车次和座位。
- 用户注册、登录。
- 按出发地、目的地、日期查询车次，查看余票和票价。
- 维护常用乘车人。
- 选择席别、乘车人、座位偏好后提交订单。
- 10 分钟内支付出票，超时自动取消并释放座位。
- 查看订单、支付、取消、退票、改签。
- 通知中心记录出票、退票、改签等消息。

## 构建

在 PowerShell 中运行：

```powershell
.\build.ps1
```

构建完成后，可执行程序位于：

```text
dist\GaotieBookingSystem\GaotieBookingSystem.exe
```

## MySQL

首次打开程序时填写本机 MySQL 连接信息。账号需要有 `CREATE DATABASE`、`CREATE TABLE`、`INSERT`、`UPDATE`、`SELECT` 权限。程序会创建默认数据库 `gaotie_booking`。
