-- 执课 · 本地模拟器测试课表
--
-- 仅用于开发/回归，会覆盖 id=1 课表里的全部课程。
-- 覆盖场景：连堂、周五同节重叠分栏、单双周、非本周课程、周六日、空白天。
-- 当前周固定为第 9 周（firstWeekStart = 2026-09-28），方便验证「非本周」与今日条。
--
-- 用法（MuMu 模拟器 ADB 端口为 7555）：
--   adb connect 127.0.0.1:7555
--   adb shell am force-stop com.zhike.schedule
--   等待 2 秒，并确认 `adb shell pidof com.zhike.schedule` 为空（否则会与 Room 的 WAL 并发写，数据可能串行）
--   adb push tools/seed_test_schedule.sql /sdcard/seed.sql
--   adb shell "cat /sdcard/seed.sql | run-as com.zhike.schedule sqlite3 databases/zhike.db"
--   adb shell rm /sdcard/seed.sql

PRAGMA wal_checkpoint(TRUNCATE);

BEGIN;

UPDATE timetables
SET name = '2026 秋 · 测试课表',
    termName = '2026-2027 学年 · 秋季学期',
    firstWeekStart = 1790524800000,
    totalWeeks = 18
WHERE id = 1;

DELETE FROM courses WHERE timetableId = 1;

INSERT INTO courses
    (name, teacher, room, dayOfWeek, startNode, step, startWeek, endWeek, weekType, colorArgb, note, timetableId)
VALUES
    ('高等数学',   '张伟', 'A101',  1, 1, 2,  1, 16, 0, -12222995, '', 1),
    ('大学英语',   '李娜', 'B203',  1, 5, 2,  1, 12, 0,  -1420446, '', 1),
    ('数据结构',   '王强', 'C305',  2, 3, 2,  1, 16, 0, -13715337, '', 1),
    ('体育',       '赵敏', '操场',  2, 7, 2,  1,  8, 0,  -6659366, '', 1),
    ('高等数学',   '张伟', 'A101',  3, 1, 2,  1, 16, 0, -12222995, '', 1),
    ('线性代数',   '陈晨', 'A102',  3, 5, 2,  1, 10, 0, -14304816, '', 1),
    ('操作系统',   '刘洋', 'D401',  4, 1, 2,  1, 16, 0,   -750284, '', 1),
    ('大学英语',   '李娜', 'B203',  4, 3, 2,  1, 12, 0,  -1420446, '', 1),
    ('形势与政策', '郑华', 'G201',  4, 5, 2,  2,  8, 0,  -1812322, '', 1),
    ('大学物理',   '孙静', 'E201',  4, 7, 2,  9, 16, 0, -13715337, '', 1),
    ('数据结构',   '王强', 'C305',  5, 1, 2,  1, 16, 0, -13715337, '', 1),
    ('程序设计',   '吴磊', '机房302', 5, 1, 3, 1, 16, 0,   -750284, '', 1),
    ('毛概',       '周涛', 'F102',  5, 5, 2,  1, 16, 0,  -1463008, '', 1),
    ('晚间选修',   '钱进', 'H301',  5, 9, 2,  1, 16, 0, -14304816, '', 1),
    ('物理实验',   '孙静', '实验楼', 6, 3, 2,  1, 16, 1, -12222995, '', 1),
    ('英语角',     '李娜', 'B203',  6, 5, 2,  1, 16, 2,  -6659366, '', 1),
    ('自习',       '',     '图书馆', 7, 3, 2,  1, 16, 0, -14304816, '', 1);

COMMIT;

PRAGMA wal_checkpoint(TRUNCATE);
