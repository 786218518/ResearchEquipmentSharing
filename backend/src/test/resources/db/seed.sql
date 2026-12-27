-- 科研设备共享平台演示种子数据（UTF-8）
-- 演示账号统一密码：Demo@12345（仅用于演示库）

INSERT INTO units (id, name) VALUES
    (1, '分析测试中心'),
    (2, '材料与器件实验中心'),
    (3, '生命科学公共平台');

INSERT INTO users (id, username, password_hash, name, role, unit_id, enabled) VALUES
    (1, 'user', '$2a$10$r7mZe5mjo9u9zpMRWwyf9OZsCrDiejQdUmajTtsceailEdSTbEZ6C', '林知行', 'USER', NULL, 1),
    (2, 'unit', '$2a$10$r7mZe5mjo9u9zpMRWwyf9OZsCrDiejQdUmajTtsceailEdSTbEZ6C', '王明远', 'UNIT', 1, 1),
    (3, 'admin', '$2a$10$r7mZe5mjo9u9zpMRWwyf9OZsCrDiejQdUmajTtsceailEdSTbEZ6C', '陈建国', 'ADMIN', NULL, 1),
    (4, 'zhangwei', '$2a$10$r7mZe5mjo9u9zpMRWwyf9OZsCrDiejQdUmajTtsceailEdSTbEZ6C', '张伟', 'USER', NULL, 1),
    (5, 'unit2', '$2a$10$r7mZe5mjo9u9zpMRWwyf9OZsCrDiejQdUmajTtsceailEdSTbEZ6C', '李静', 'UNIT', 2, 1);

INSERT INTO instruments (
    id, name, model, category, unit_id, lab, campus, location,
    description, specs, image_key, status, review_status, reason, open_start, open_end
) VALUES
    (1, '场发射扫描电子显微镜', 'GeminiSEM 500', '显微成像', 1, '微纳表征实验室', '北辰校区', '实验楼 A302',
     '用于金属、陶瓷、半导体及高分子材料的表面微观形貌高分辨观察与元素能谱微区分析。',
     '加速电压 0.02-30 kV；二次电子分辨率 0.5 nm @15 kV；配备 Oxford 能谱探测器。',
     'microscope', 'AVAILABLE', 'APPROVED', NULL, '09:00', '17:00'),

    (2, '激光共聚焦显微镜', 'TCS SP8', '显微成像', 3, '细胞成像实验室', '北辰校区', '生命科学楼 C205',
     '支持活细胞多通道荧光成像、三维断层扫描与荧光共振能量转移分析。',
     '激光谱线 405/488/552/638 nm；最高扫描帧率 428 fps；配备恒温培养载物台。',
     'microscope', 'AVAILABLE', 'APPROVED', NULL, '09:00', '18:00'),

    (3, '高分辨透射电子显微镜', 'Talos F200X', '显微成像', 2, '电镜分析中心', '红桥校区', '材料楼 B108',
     '面向晶体结构解析、纳米颗粒晶格成像以及高角度环形暗场元素分布表征。',
     '加速电压 200 kV；点分辨率 0.25 nm；信息分辨率 0.12 nm；集成四探头 EDS。',
     'microscope', 'AVAILABLE', 'APPROVED', NULL, '08:00', '16:00'),

    (4, '傅里叶变换红外光谱仪', 'Nicolet iS50', '光谱分析', 1, '分子光谱实验室', '北辰校区', '实验楼 A214',
     '适用于有机物、高分子及无机材料官能团定性识别与定量分析，支持透射及 ATR 模式。',
     '光谱范围 7800-350 cm-1；分辨率优于 0.09 cm-1；信噪比 55000:1。',
     'spectroscopy', 'AVAILABLE', 'APPROVED', NULL, '09:00', '17:00'),

    (5, '共聚焦显微拉曼光谱仪', 'LabRAM HR Evolution', '光谱分析', 1, '光学分析实验室', '红桥校区', '理学楼 D301',
     '可对二维材料、碳材料、催化剂与药物晶型进行无损拉曼成像及应力分析。',
     '激光波长 532/633/785 nm；光谱分辨率 0.35 cm-1；XYZ 自动三维位移台。',
     'spectroscopy', 'AVAILABLE', 'APPROVED', NULL, '09:00', '17:00'),

    (6, '紫外-可见-近红外分光光度计', 'Lambda 1050+', '光谱分析', 2, '光电测试实验室', '北辰校区', '信息与材料楼 B412',
     '用于薄膜透射率、反射率、带隙计算及溶液吸光度宽波段精密测定。',
     '波长范围 175-3300 nm；配备 150 mm 积分球附件；波长准确度 ±0.08 nm。',
     'spectroscopy', 'AVAILABLE', 'APPROVED', NULL, '08:00', '17:00'),

    (7, '超高效液相色谱-三重四极杆质谱联用仪', 'ACQUITY UPLC-Xevo TQ-S', '色谱质谱', 1, '色谱分析实验室', '北辰校区', '实验楼 A118',
     '针对环境污染物、代谢组小分子及食品添加剂的高灵敏度定量检测。',
     '耐压 15000 psi；ESI/APCI 离子源；质量范围 m/z 2-2048；MRM 切换速率快。',
     'chromatography', 'AVAILABLE', 'APPROVED', NULL, '09:00', '17:00'),

    (8, '气相色谱-质谱联用仪', '8890-5977C', '色谱质谱', 1, '有机分析实验室', '红桥校区', '化学楼 C106',
     '用于挥发性及半挥发性有机化合物的分离、定性检索与痕量定量分析。',
     '柱温箱最高 450 ℃；EI 源灵敏度 1 pg 八氟萘 S/N > 1500:1；配自动进样器。',
     'chromatography', 'MAINTENANCE', 'APPROVED', NULL, '09:00', '16:00'),

    (9, 'X射线衍射仪', 'D8 ADVANCE', '材料表征', 2, '结构表征实验室', '北辰校区', '材料楼 A201',
     '用于粉末、薄膜及块体材料的物相检索、晶胞参数精修与残余应力测试。',
     'Cu 靶辐射 40 kV/40 mA；测角仪最小步进 0.0001°；支持掠入射与变温附件。',
     'materials', 'AVAILABLE', 'APPROVED', NULL, '09:00', '17:00'),

    (10, '同步热分析仪', 'STA 449 F5', '材料表征', 2, '热分析实验室', '红桥校区', '材料楼 C305',
     '可同步完成样品的热重（TG）与差示扫描量热（DSC）测量，评估热稳定性与相变焓。',
     '温度范围 RT-1600 ℃；升温速率 0.001-50 K/min；支持氮气、氩气与空气气氛。',
     'materials', 'AVAILABLE', 'APPROVED', NULL, '09:00', '17:00'),

    (11, '实时荧光定量PCR仪', 'CFX Opus 96', '生命科学', 3, '分子生物学实验室', '北辰校区', '生命科学楼 B110',
     '适用于基因表达定量、病原体核酸检测及单核苷酸多态性分型分析。',
     '96 孔反应模块；6 色光学检测通道；温度梯度范围 30-100 ℃。',
     'biology', 'AVAILABLE', 'APPROVED', NULL, '08:00', '18:00'),

    (12, '电子万能材料试验机', 'Instron 5967', '其他仪器', 2, '力学性能实验室', '红桥校区', '工程楼 E102',
     '用于金属、复合材料、薄膜及生物支架的拉伸、压缩、弯曲和剥离力学测试。',
     '最大载荷 30 kN；位移分辨率 0.015 μm；配视频引伸计与高低温环境箱。',
     'other', 'AVAILABLE', 'APPROVED', NULL, '09:00', '17:00'),

    (13, '原子力显微镜', 'Dimension Icon', '显微成像', 1, '表面分析实验室', '北辰校区', '实验楼 A315',
     '用于纳米尺度表面形貌起伏、力学模量及电学特性原位表征。',
     'XY 扫描范围 90 μm；Z 方向噪声 < 0.03 nm；支持轻敲、接触与 PeakForce 模式。',
     'microscope', 'AVAILABLE', 'PENDING', NULL, '09:00', '17:00'),

    (14, '比表面及孔隙度分析仪', 'ASAP 2460', '材料表征', 2, '吸附测试实验室', '北辰校区', '材料楼 A310',
     '用于多孔材料 BET 比表面积、微孔与介孔孔径分布测定。',
     '四站分析端口；比表面积下限 0.0005 m2/g；支持 N2/Ar/CO2 吸附介质。',
     'materials', 'AVAILABLE', 'PENDING', NULL, '09:00', '17:00'),

    (15, '荧光分光光度计', 'F-7100', '光谱分析', 1, '分子光谱实验室', '红桥校区', '理学楼 D205',
     '用于荧光探针量子产率、磷光寿命及三维荧光光谱采集。',
     '波长范围 200-900 nm；扫描速度最高 60000 nm/min；信噪比 8000:1。',
     'spectroscopy', 'AVAILABLE', 'REJECTED', '缺少最新校准证书说明及制样规范，请补充后重新提交审核。', '09:00', '17:00');

-- 预约数据（使用相对日期确保演示与测试始终位于有效窗口）
INSERT INTO bookings (
    id, instrument_id, user_id, booking_date, start_time, end_time,
    purpose, status, reason, active_slot
) VALUES
    (1, 1, 1, DATE_SUB(CURDATE(), INTERVAL 5 DAY), '10:00', '11:00', '锂电正极材料表面形貌观察', 'COMPLETED', NULL, 1),
    (2, 1, 4, DATE_SUB(CURDATE(), INTERVAL 3 DAY), '14:00', '15:00', '铝合金断口微区能谱分析', 'COMPLETED', NULL, 1),
    (3, 4, 1, DATE_SUB(CURDATE(), INTERVAL 4 DAY), '09:00', '10:00', '聚氨酯膜材料官能团表征', 'COMPLETED', NULL, 1),
    (4, 9, 4, DATE_SUB(CURDATE(), INTERVAL 2 DAY), '11:00', '12:00', '氧化钛粉末物相分析', 'COMPLETED', NULL, 1),
    (5, 11, 1, DATE_SUB(CURDATE(), INTERVAL 1 DAY), '15:00', '16:00', '目标基因表达量定量检测', 'COMPLETED', NULL, 1),
    (6, 1, 1, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '09:00', '10:00', '催化剂载体微观孔隙成像', 'APPROVED', NULL, 1),
    (7, 4, 4, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '14:00', '15:00', '改性树脂红外 ATR 检测', 'PENDING', NULL, 1),
    (8, 7, 1, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '10:00', '11:00', '水样中痕量有机物定量分析', 'PENDING', NULL, 1),
    (9, 9, 1, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '15:00', '16:00', '钙钛矿薄膜掠入射衍射', 'APPROVED', NULL, 1),
    (10, 5, 4, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '10:00', '11:00', '石墨烯层数与缺陷拉曼峰检测', 'REJECTED', '所选日期实验室安排设备校准，请改约其他日期。', NULL),
    (11, 12, 1, DATE_ADD(CURDATE(), INTERVAL 4 DAY), '13:00', '14:00', '碳纤维复合材料拉伸强度测试', 'CANCELLED', NULL, NULL);

INSERT INTO ratings (id, booking_id, instrument_id, user_id, score, comment, created_at) VALUES
    (1, 1, 1, 1, 5, '成像分辨率很高，实验老师提前协助调试了参数，效率很好。', DATE_SUB(NOW(), INTERVAL 4 DAY)),
    (2, 2, 1, 4, 4, '能谱采集稳定，整体预约体验顺畅，建议补充制样耗时提示。', DATE_SUB(NOW(), INTERVAL 2 DAY)),
    (3, 3, 4, 1, 5, 'ATR 附件干净整洁，测试数据重复性好。', DATE_SUB(NOW(), INTERVAL 3 DAY)),
    (4, 4, 9, 4, 5, '物相扫描速度很快，报告导出方便。', DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO news (id, title, content, created_at) VALUES
    (1, '关于规范冬季大型科研仪器预约与取消流程的通知',
     '为提高大型仪器共享机时利用率，请各位师生在确认实验方案后再提交预约；如需变更时间，请在审批前及时取消，释放时段供其他课题组使用。',
     DATE_SUB(NOW(), INTERVAL 7 DAY)),
    (2, '分析测试中心电镜类设备开放夜间加测预约说明',
     '场发射扫描电子显微镜近期使用需求较多，管理单位将根据申请情况动态评估延长开放时段，具体以仪器详情页可约时段为准。',
     DATE_SUB(NOW(), INTERVAL 5 DAY)),
    (3, '红桥校区气相色谱-质谱联用仪例行维护公告',
     '气相色谱-质谱联用仪（8890-5977C）正在进行进样口与离子源清洁校准，状态已调整为维护中，恢复时间将另行通知。',
     DATE_SUB(NOW(), INTERVAL 2 DAY)),
    (4, '科研设备共享平台新一批测试仪器上线试运行',
     '材料表征与生命科学公共平台已完成首批共享仪器信息核验与机时配置，欢迎校内课题组检索预约并反馈使用建议。',
     DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO feedback (id, user_id, content, reply, created_at, replied_at) VALUES
    (1, 1, '希望在仪器详情页进一步补充送样前的干燥与尺寸要求，减少现场返工。',
     '感谢建议，已通知各管理单位在仪器简介及技术参数中逐步完善制样注意事项。',
     DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
    (2, 4, '部分热门电镜设备上午时段比较紧张，是否考虑增加预约提醒功能？',
     NULL,
     DATE_SUB(NOW(), INTERVAL 1 DAY), NULL);
