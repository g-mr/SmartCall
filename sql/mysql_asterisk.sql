
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for alembic_version
-- ----------------------------
DROP TABLE IF EXISTS `alembic_version`;
CREATE TABLE `alembic_version`  (
  `version_num` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  PRIMARY KEY (`version_num`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of alembic_version
-- ----------------------------
INSERT INTO `alembic_version` VALUES ('abdc9ede147d');

-- ----------------------------
-- Table structure for cdr
-- ----------------------------
DROP TABLE IF EXISTS `cdr`;
CREATE TABLE `cdr`  (
  `accountcode` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `src` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dst` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dcontext` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `clid` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `channel` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dstchannel` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `lastapp` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `lastdata` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `start` datetime(0) NULL DEFAULT NULL,
  `answer` datetime(0) NULL DEFAULT NULL,
  `end` datetime(0) NULL DEFAULT NULL,
  `calldate` datetime(0) NULL DEFAULT NULL,
  `duration` int(0) NULL DEFAULT NULL,
  `billsec` int(0) NULL DEFAULT NULL,
  `disposition` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `amaflags` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `userfield` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `uniqueid` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `linkedid` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `peeraccount` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sequence` int(0) NULL DEFAULT NULL
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cdr
-- ----------------------------
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000001', '', 'StopMixMonitor', '0x7fcec4005d10', NULL, NULL, NULL, '2026-01-26 08:43:28', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000002', '', 'Hangup', '', NULL, NULL, NULL, '2026-01-26 08:43:53', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000003', '', 'StopMixMonitor', '0x7fcd94003200', NULL, NULL, NULL, '2026-01-26 09:03:29', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', '', 'StopMixMonitor', '0x7f26b800fdb0', NULL, NULL, NULL, '2026-01-27 18:44:10', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', '', 'StopMixMonitor', '0x7fd51800d1e0', NULL, NULL, NULL, '2026-01-27 18:51:42', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6004', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', '', 'Hangup', '', NULL, NULL, NULL, '2026-01-30 17:26:07', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6004', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000001', '', 'Hangup', '', NULL, NULL, NULL, '2026-01-30 17:27:29', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6004', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000002', '', 'StopMixMonitor', '0x7f69b800d2d0', NULL, NULL, NULL, '2026-01-30 17:29:13', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', 'PJSIP/6002-00000001', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 09:08:25', 6, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000002', 'PJSIP/6002-00000003', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 09:10:23', 6, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000004', 'PJSIP/6002-00000005', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 09:14:31', 10, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000006', 'PJSIP/6002-00000007', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 09:15:23', 11, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', 'PJSIP/6002-00000001', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 16:20:33', 5, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000002', 'PJSIP/6002-00000003', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 16:23:20', 7, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000004', 'PJSIP/6002-00000005', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 16:29:56', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000006', 'PJSIP/6002-00000007', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-03 16:30:19', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '07553331845', '6010', 'outbound-dialer', '\"\" <07553331845>', 'PJSIP/6003-0000000a', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-03 17:13:49', 6, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', 'PJSIP/6002-00000001', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-04 15:49:36', 8, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000002', 'PJSIP/6002-00000003', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-04 16:01:27', 5, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000004', 'PJSIP/6002-00000005', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-04 16:03:14', 9, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000006', 'PJSIP/6002-00000007', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-04 16:04:22', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000008', 'PJSIP/6002-00000009', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-04 16:05:43', 14, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000000a', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-04 16:31:00', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-06 10:24:47', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000001', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-06 10:29:07', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000002', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-06 10:31:32', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000003', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-06 10:43:34', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000004', '', 'StopMixMonitor', '0x7f415400d620', NULL, NULL, NULL, '2026-02-06 10:51:24', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000005', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-06 10:59:50', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000006', 'PJSIP/6002-00000007', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-06 11:00:26', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000008', 'PJSIP/6002-00000009', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-06 11:13:42', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6002', '6010', 'from-internal', '\"6002\" <6002>', 'PJSIP/6002-0000000a', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/6002/recording_20260206111437.wav', NULL, NULL, NULL, '2026-02-06 11:14:37', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6002', '6010', 'from-internal', '\"6002\" <6002>', 'PJSIP/6002-0000000b', '', 'StopMixMonitor', '0x7f415c017d80', NULL, NULL, NULL, '2026-02-06 11:16:56', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000000c', 'PJSIP/6002-0000000d', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-06 11:18:42', 6, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000000e', 'PJSIP/6002-0000000f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-06 11:19:35', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000010', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-06 11:20:06', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000011', 'PJSIP/6002-00000012', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-06 11:20:26', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000013', 'PJSIP/6002-00000014', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-06 11:22:53', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000015', '', 'StopMixMonitor', '0x7f416c019ed0', NULL, NULL, NULL, '2026-02-06 11:46:18', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000016', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/6003/recording_20260206191426.wav', NULL, NULL, NULL, '2026-02-06 19:14:26', 6, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6010', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000000', '', 'StopMixMonitor', '0x7fe440014c30', NULL, NULL, NULL, '2026-02-11 15:42:29', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000000', 'PJSIP/6003-00000001', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-14 10:47:47', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000002', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260214104945.', NULL, NULL, NULL, '2026-02-14 10:49:45', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000003', '', 'StopMixMonitor', '0x7fc3e800d370', NULL, NULL, NULL, '2026-02-14 10:52:58', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000004', '', 'StopMixMonitor', '0x7fc400010bb0', NULL, NULL, NULL, '2026-02-14 10:54:36', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000005', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260214105533.', NULL, NULL, NULL, '2026-02-14 10:55:33', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000006', '', 'StopMixMonitor', '0x7fc3f400ca90', NULL, NULL, NULL, '2026-02-14 10:57:25', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000007', '', 'StopMixMonitor', '0x7fc3f401c300', NULL, NULL, NULL, '2026-02-14 11:00:06', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000000', '', 'StopMixMonitor', '0x7f1f3c00d840', NULL, NULL, NULL, '2026-02-14 11:05:06', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000001', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-14 11:06:46', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000002', 'PJSIP/6002-00000003', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:08:54', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000004', '', 'StopMixMonitor', '0x7f1fbc00fda0', NULL, NULL, NULL, '2026-02-14 11:10:21', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000005', '', 'StopMixMonitor', '0x7f1fb0005b90', NULL, NULL, NULL, '2026-02-14 11:25:55', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000006', 'PJSIP/6002-00000007', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:33:58', 7, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000008', 'PJSIP/6002-00000009', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:34:19', 4, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000000a', 'PJSIP/6002-0000000b', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:34:46', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000000c', 'PJSIP/6002-0000000d', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:37:39', 18, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000000e', 'PJSIP/6002-0000000f', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:38:42', 7, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000010', 'PJSIP/6002-00000011', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:40:36', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000012', '', 'StopMixMonitor', '0x7f1fb00116f0', NULL, NULL, NULL, '2026-02-14 11:41:33', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000013', 'PJSIP/6002-00000014', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:42:59', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000015', '', 'StopMixMonitor', '0x7f1f54004900', NULL, NULL, NULL, '2026-02-14 11:46:12', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000016', 'PJSIP/6002-00000017', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:46:52', 16, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000018', '', 'StopMixMonitor', '0x7f1fa00112c0', NULL, NULL, NULL, '2026-02-14 11:47:32', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000019', 'PJSIP/6002-0000001a', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:54:10', 26, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001b', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260214115703.', NULL, NULL, NULL, '2026-02-14 11:57:03', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000001c', 'PJSIP/6002-0000001d', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 11:58:45', 80, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000001e', 'PJSIP/6002-0000001f', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 12:05:08', 46, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000020', 'PJSIP/6002-00000021', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 12:05:58', 21, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000022', '', 'StopMixMonitor', '0x7f1e9400e170', NULL, NULL, NULL, '2026-02-14 12:07:08', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000023', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260214121357.', NULL, NULL, NULL, '2026-02-14 12:13:57', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000024', '', 'StopMixMonitor', '0x7f1fa80064f0', NULL, NULL, NULL, '2026-02-14 12:14:25', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000025', '', 'StopMixMonitor', '0x7f1f440215b0', NULL, NULL, NULL, '2026-02-14 12:47:35', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000026', 'PJSIP/6002-00000027', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 13:13:03', 50, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000028', 'PJSIP/6002-00000029', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 13:15:40', 77, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000002a', 'PJSIP/6002-0000002b', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 13:36:18', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000002c', 'PJSIP/6002-0000002d', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 13:37:51', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-0000002e', 'PJSIP/6002-0000002f', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 13:40:42', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000030', 'PJSIP/6002-00000031', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 13:41:03', 2, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6003', '6002', 'from-internal', '\"6003\" <6003>', 'PJSIP/6003-00000032', 'PJSIP/6002-00000033', 'Dial', 'PJSIP/6002', NULL, NULL, NULL, '2026-02-14 13:41:28', 44, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000034', '', 'StopMixMonitor', '0x7f1f44008f10', NULL, NULL, NULL, '2026-02-14 13:42:45', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000035', '', 'StopMixMonitor', '0x7f1f5400a390', NULL, NULL, NULL, '2026-02-14 13:46:02', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000036', '', 'StopMixMonitor', '0x7f1f4c010d00', NULL, NULL, NULL, '2026-02-14 13:49:43', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000037', '', 'StopMixMonitor', '0x7f1e94017500', NULL, NULL, NULL, '2026-02-14 13:50:54', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000038', '', 'StopMixMonitor', '0x7f1e88005bd0', NULL, NULL, NULL, '2026-02-14 13:52:13', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000039', '', 'StopMixMonitor', '0x7f1f54006410', NULL, NULL, NULL, '2026-02-14 13:54:03', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000003a', '', 'StopMixMonitor', '0x7f1f4c016230', NULL, NULL, NULL, '2026-02-14 14:00:33', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000000', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260224091550.', NULL, NULL, NULL, '2026-02-24 09:15:50', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000002', 'PJSIP/6003-00000003', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-24 09:35:44', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000001', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260224093046.', NULL, NULL, NULL, '2026-02-24 09:30:46', 677, 677, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000004', 'PJSIP/6003-00000005', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-24 11:07:25', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000000', 'PJSIP/6002-00000001', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 09:49:37', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000002', 'PJSIP/6003-00000003', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 09:50:21', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000004', 'PJSIP/6002-00000005', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 09:50:48', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000004', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 09:51:24', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000006', '', 'StopMixMonitor', '0x7f413800ddb0', NULL, NULL, NULL, '2026-02-25 09:52:20', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000007', 'PJSIP/6003-00000008', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 09:53:44', 7, 7, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000009', '', 'StopMixMonitor', '0x7f414000bb80', NULL, NULL, NULL, '2026-02-25 12:05:01', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000a', '', 'StopMixMonitor', '0x7f414802f850', NULL, NULL, NULL, '2026-02-25 12:06:44', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000b', 'PJSIP/6002-0000000c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 12:07:15', 8, 8, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000d', '', 'StopMixMonitor', '0x7f41a80062d0', NULL, NULL, NULL, '2026-02-25 14:41:03', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000e', '', 'StopMixMonitor', '0x7f41bc010630', NULL, NULL, NULL, '2026-02-25 14:41:51', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000f', '', 'StopMixMonitor', '0x7f413800c520', NULL, NULL, NULL, '2026-02-25 14:42:36', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000010', 'PJSIP/6002-00000011', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 14:43:26', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000010', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 14:43:52', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000012', '', 'StopMixMonitor', '0x7f4148006750', NULL, NULL, NULL, '2026-02-25 14:45:20', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000013', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 14:49:16', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000014', 'PJSIP/6002-00000015', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 14:49:47', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000014', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 14:50:02', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000016', '', 'StopMixMonitor', '0x7f414800f670', NULL, NULL, NULL, '2026-02-25 14:50:15', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000017', 'PJSIP/6002-00000018', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:19:39', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000017', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 15:19:59', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000019', 'PJSIP/6002-0000001a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:22:21', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001b', 'PJSIP/6002-0000001c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:23:58', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001d', '', 'StopMixMonitor', '0x7f41a8027780', NULL, NULL, NULL, '2026-02-25 15:24:47', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001e', 'PJSIP/6002-0000001f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:25:13', 16, 16, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000020', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 15:26:23', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000021', 'PJSIP/6002-00000022', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:26:48', 10, 10, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000023', 'PJSIP/6002-00000024', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:28:24', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000025', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 15:29:04', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000026', 'PJSIP/6002-00000027', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:29:27', 14, 14, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000028', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 15:31:02', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000029', 'PJSIP/6002-0000002a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:35:48', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000002b', 'PJSIP/6002-0000002c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:39:10', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000002d', 'PJSIP/6002-0000002e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:47:50', 16, 16, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000002f', 'PJSIP/6002-00000030', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 15:49:16', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000031', 'PJSIP/6002-00000032', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 16:34:32', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000033', '', 'StopMixMonitor', '0x7f407800bee0', NULL, NULL, NULL, '2026-02-25 16:34:58', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000034', '', 'StopMixMonitor', '0x7f414000db50', NULL, NULL, NULL, '2026-02-25 16:35:59', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000035', '', 'StopMixMonitor', '0x7f413c032780', NULL, NULL, NULL, '2026-02-25 17:21:07', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000036', 'PJSIP/6002-00000037', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:23:02', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', 'Unknown', '6010', 'from-internal', '\"Unknown\" <Unknown>', 'PJSIP/fxogateway-00000038', 'PJSIP/6002-00000039', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:27:18', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', 'Unknown', '6010', 'from-internal', '\"Unknown\" <Unknown>', 'PJSIP/fxogateway-00000038', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 17:27:32', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003a', 'PJSIP/6002-0000003b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:28:11', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003a', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 17:28:29', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003c', 'PJSIP/6002-0000003d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:33:43', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003e', 'PJSIP/6002-0000003f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:35:27', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000040', 'PJSIP/6002-00000041', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:36:59', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000042', 'PJSIP/6002-00000043', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:38:43', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000044', 'PJSIP/6002-00000045', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:39:43', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000046', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 17:41:38', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000047', 'PJSIP/6002-00000048', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:42:32', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000049', 'PJSIP/6003-0000004a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:43:28', 5, 5, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000004b', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 17:43:50', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000004c', 'PJSIP/6002-0000004d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:45:02', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000004e', 'PJSIP/6003-0000004f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:45:33', 43, 43, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000004e', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 17:46:17', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000050', 'PJSIP/6002-00000051', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:48:43', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000052', 'PJSIP/6003-00000053', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:49:16', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000054', 'PJSIP/6002-00000055', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:50:27', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000056', 'PJSIP/6002-00000057', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:51:20', 14, 14, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000058', 'PJSIP/6002-00000059', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:55:52', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000058', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 17:56:10', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000005a', '', 'StopMixMonitor', '0x7f41a8001d40', NULL, NULL, NULL, '2026-02-25 17:59:09', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000005b', 'PJSIP/6002-0000005c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 17:59:24', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000005d', 'PJSIP/6002-0000005e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:00:14', 11, 11, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000005f', 'PJSIP/6002-00000060', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:07:32', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000061', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260225181017.', NULL, NULL, NULL, '2026-02-25 18:10:17', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000062', 'PJSIP/6002-00000063', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:12:56', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000062', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 18:13:20', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000064', 'PJSIP/6002-00000065', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:17:00', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000064', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 18:17:16', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000066', 'PJSIP/6003-00000067', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:18:04', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000066', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 18:18:31', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000068', 'PJSIP/6002-00000069', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:20:35', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000068', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 18:20:51', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-0000006a', '', 'StopMixMonitor', '0x7f4058001150', NULL, NULL, NULL, '2026-02-25 18:20:55', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000006b', 'PJSIP/6002-0000006c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:23:31', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000006d', 'PJSIP/6002-0000006e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:24:22', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000006d', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 18:24:41', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-0000006f', 'PJSIP/6002-00000070', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-25 18:25:40', 41, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-0000006f', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-25 18:26:21', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000000', '', 'StopMixMonitor', '0x7fb96400f930', NULL, NULL, NULL, '2026-02-26 09:05:57', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000001', 'PJSIP/6002-00000002', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:06:32', 22, 22, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000003', 'PJSIP/6002-00000004', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:12:27', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000005', 'PJSIP/6002-00000006', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:16:43', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000007', 'PJSIP/6002-00000008', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:20:48', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000009', 'PJSIP/6002-0000000a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:26:03', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000b', '', 'StopMixMonitor', '0x7fb9d8013600', NULL, NULL, NULL, '2026-02-26 09:34:24', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000c', 'PJSIP/6002-0000000d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:35:06', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000c', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 09:35:24', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000000e', 'PJSIP/6002-0000000f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:42:00', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000010', 'PJSIP/6002-00000011', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 09:55:41', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000012', 'PJSIP/6002-00000013', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:01:26', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000014', 'PJSIP/6002-00000015', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:02:34', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000016', 'PJSIP/6002-00000017', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:05:00', 9, 9, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000018', 'PJSIP/6002-00000019', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:10:01', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001a', 'PJSIP/6002-0000001b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:11:14', 24, 24, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001c', 'PJSIP/6002-0000001d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:12:34', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001c', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 10:12:53', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001e', '', 'StopMixMonitor', '0x7fb974008430', NULL, NULL, NULL, '2026-02-26 10:13:44', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000001f', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 10:14:12', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000020', 'PJSIP/6002-00000021', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:14:46', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000022', 'PJSIP/6002-00000023', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:16:04', 15, 15, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000024', 'PJSIP/6002-00000025', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:18:09', 19, 19, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000026', 'PJSIP/6002-00000027', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:19:58', 14, 14, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000028', 'PJSIP/6002-00000029', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:21:32', 15, 15, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000002a', 'PJSIP/6002-0000002b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:24:17', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000002c', 'PJSIP/6003-0000002d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:25:07', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000002e', 'PJSIP/6002-0000002f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:25:42', 16, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000002e', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 10:25:58', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000030', 'PJSIP/6002-00000031', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:26:27', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000032', 'PJSIP/6002-00000033', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:26:53', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000032', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 10:27:04', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000034', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/Incoming/recording_20260226104503.', NULL, NULL, NULL, '2026-02-26 10:45:03', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000035', 'PJSIP/6002-00000036', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:45:38', 15, 15, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000037', 'PJSIP/6002-00000038', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:46:44', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000039', 'PJSIP/6002-0000003a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:47:25', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003b', 'PJSIP/6002-0000003c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:57:06', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003b', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 10:57:20', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003d', 'PJSIP/6002-0000003e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 10:58:40', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003d', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 10:58:48', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003f', 'PJSIP/6002-00000040', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:07:51', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000003f', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 11:08:04', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000041', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 11:08:19', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000042', 'PJSIP/6002-00000043', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:08:42', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000042', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 11:08:50', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000044', 'PJSIP/6002-00000045', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:29:20', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000044', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 11:29:38', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000046', 'PJSIP/6002-00000047', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:33:09', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000048', 'PJSIP/6002-00000049', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:34:32', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000004a', 'PJSIP/6002-0000004b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:35:04', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000004a', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 11:35:16', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000004c', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 11:37:03', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000004d', 'PJSIP/6002-0000004e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:37:40', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000004f', 'PJSIP/6002-00000050', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:42:50', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000051', 'PJSIP/6002-00000052', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 11:51:13', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000051', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 11:51:30', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000053', '', 'StopMixMonitor', '0x7fb8a8011520', NULL, NULL, NULL, '2026-02-26 12:06:47', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000054', 'PJSIP/6002-00000055', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:07:52', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000054', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 12:08:14', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000056', 'PJSIP/6002-00000057', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:08:32', 14, 14, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000058', 'PJSIP/6002-00000059', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:09:11', 15, 15, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000005a', 'PJSIP/6002-0000005b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:11:17', 10, 10, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000005c', 'PJSIP/6002-0000005d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:12:05', 6, 6, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-0000005e', 'PJSIP/6002-0000005f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:12:42', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13347160164', '6010', 'from-internal', '\"Incoming\" <13347160164>', 'PJSIP/fxogateway-00000060', 'PJSIP/6002-00000061', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:15:01', 6, 6, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000062', 'PJSIP/6002-00000063', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 12:20:01', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000062', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 12:20:08', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000064', 'PJSIP/6002-00000065', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 14:39:06', 8, 8, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000066', 'PJSIP/6003-00000067', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 14:40:55', 18, 18, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000068', 'PJSIP/6002-00000069', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 14:42:21', 45, 45, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-0000006a', 'PJSIP/6002-0000006b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 14:50:59', 45, 45, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000006c', 'PJSIP/6002-0000006d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 15:06:00', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000006c', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 15:06:18', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000006e', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 15:07:39', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-0000006f', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 15:08:05', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000070', 'PJSIP/6002-00000071', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 15:08:30', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000070', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 15:08:56', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000072', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 15:11:17', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000073', 'PJSIP/6002-00000074', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 15:11:44', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15754922923', '6010', 'from-internal', '\"Incoming\" <15754922923>', 'PJSIP/fxogateway-00000073', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-26 15:12:03', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000075', 'PJSIP/6002-00000076', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-26 15:22:14', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6002', '6010', 'from-internal', '\"6002\" <6002>', 'PJSIP/6002-00000077', '', 'AGI', 'agi://localhost/callin.agi?type=1&path=/data/6002/recording_20260227104621.wav', NULL, NULL, NULL, '2026-02-27 10:46:20', 6, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000000', 'PJSIP/6002-00000001', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-27 11:15:52', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000000', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-27 11:16:13', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000002', 'PJSIP/6002-00000003', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-27 11:25:26', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15540960623', '6010', 'from-internal', '\"Incoming\" <15540960623>', 'PJSIP/fxogateway-00000002', '', 'Hangup', '', NULL, NULL, NULL, '2026-02-27 11:25:44', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '013299593554', '6010', 'from-internal', '\"Incoming\" <013299593554>', 'PJSIP/fxogateway-00000004', 'PJSIP/6002-00000005', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-02-27 12:20:10', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000000', '', 'StopMixMonitor', '0x740368007090', NULL, NULL, NULL, '2026-03-15 00:29:50', 13, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000001', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-15 00:32:46', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000002', '', 'StopMixMonitor', '0x7402ec00a150', NULL, NULL, NULL, '2026-03-15 00:35:11', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000003', '', 'StopMixMonitor', '0x7403680148f0', NULL, NULL, NULL, '2026-03-15 02:04:30', 17, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000000', '', 'StopMixMonitor', '0x7364a8006ae0', NULL, NULL, NULL, '2026-03-15 15:05:34', 51, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000001', '', 'StopMixMonitor', '0x736444036fa0', NULL, NULL, NULL, '2026-03-15 15:11:35', 78, 77, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000002', '', 'StopMixMonitor', '0x736440006a10', NULL, NULL, NULL, '2026-03-15 15:42:22', 67, 66, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000003', '', 'StopMixMonitor', '0x7364a8016180', NULL, NULL, NULL, '2026-03-15 15:43:59', 45, 45, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000004', '', 'MixMonitor', '/data/88888888/voice/2033117465925521408.wav,r(/data/88888888/voice/user_203311', NULL, NULL, NULL, '2026-03-15 17:45:48', 1374, 1373, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '99999', 'outbound-dialer', '\"12345678\" <12345678>', 'PJSIP/12345678-00000005', '', 'MixMonitor', '/data/12345678/voice/2033118355273158656.wav,r(/data/12345678/voice/user_203311', NULL, NULL, NULL, '2026-03-15 17:49:18', 1164, 1164, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000006', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-15 18:09:12', 5, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000008', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-15 18:10:29', 1, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '99999', 'outbound-dialer', '\"12345678\" <12345678>', 'PJSIP/12345678-00000007', '', 'MixMonitor', '/data/12345678/voice/2033123598614577152.wav,r(/data/12345678/voice/user_203312', NULL, NULL, NULL, '2026-03-15 18:10:08', 1000, 999, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000009', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-15 18:27:10', 3, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-0000000a', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-15 18:34:51', 2, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-0000000d', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-15 18:38:39', 4, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-0000000f', '', 'StopMixMonitor', '0x73644402a960', NULL, NULL, NULL, '2026-03-15 18:40:57', 10, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-0000000e', '', 'StopMixMonitor', '0x73643c0014b0', NULL, NULL, NULL, '2026-03-15 18:40:31', 388, 384, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000010', '', 'StopMixMonitor', '0x736450024090', NULL, NULL, NULL, '2026-03-15 18:48:27', 14, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000011', '', 'StopMixMonitor', '0x73645001a960', NULL, NULL, NULL, '2026-03-15 18:52:06', 12, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000012', '', 'StopMixMonitor', '0x73645001a930', NULL, NULL, NULL, '2026-03-15 18:52:51', 10, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000013', '', 'StopMixMonitor', '0x7364bc02e680', NULL, NULL, NULL, '2026-03-15 18:53:32', 84, 82, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000014', '', 'StopMixMonitor', '0x73645002aac0', NULL, NULL, NULL, '2026-03-15 18:59:28', 39, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000015', '', 'StopMixMonitor', '0x7364400332f0', NULL, NULL, NULL, '2026-03-15 19:18:12', 13, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000016', '', 'StopMixMonitor', '0x73644000b480', NULL, NULL, NULL, '2026-03-15 19:19:46', 6, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000017', '', 'StopMixMonitor', '0x73644002d780', NULL, NULL, NULL, '2026-03-15 19:20:33', 17, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-00000019', '', 'StopMixMonitor', '0x7364400332c0', NULL, NULL, NULL, '2026-03-15 19:22:02', 14, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-0000001a', '', 'StopMixMonitor', '0x7364400012c0', NULL, NULL, NULL, '2026-03-15 19:23:09', 12, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', 'robot', 'outbound-dialer', '\"\" <12345678>', 'PJSIP/88888888-0000001b', '', 'StopMixMonitor', '0x73643c05e8f0', NULL, NULL, NULL, '2026-03-15 19:31:03', 34, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001c', '', 'StopMixMonitor', '0x73644402a8c0', NULL, NULL, NULL, '2026-03-15 19:51:55', 9, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001d', '', 'StopMixMonitor', '0x73644402bf90', NULL, NULL, NULL, '2026-03-15 20:01:11', 17, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001e', '', 'StopMixMonitor', '0x73643c00fe30', NULL, NULL, NULL, '2026-03-15 20:03:41', 27, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001f', '', 'StopMixMonitor', '0x73645001f7e0', NULL, NULL, NULL, '2026-03-16 09:06:43', 14, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000020', '', 'StopMixMonitor', '0x73644000ac20', NULL, NULL, NULL, '2026-03-16 09:23:34', 12, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000021', '', 'StopMixMonitor', '0x7364bc0226e0', NULL, NULL, NULL, '2026-03-16 09:25:34', 8, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000022', '', 'AGI', 'agi://localhost/call.agi?type=2', NULL, NULL, NULL, '2026-03-16 09:27:54', 98, 92, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000023', '', 'AGI', 'agi://localhost/call.agi?type=2', NULL, NULL, NULL, '2026-03-16 09:30:14', 285, 282, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000024', '', 'StopMixMonitor', '0x73644002f6a0', NULL, NULL, NULL, '2026-03-16 09:59:34', 183, 180, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000025', '', 'StopMixMonitor', '0x7364ac0020d0', NULL, NULL, NULL, '2026-03-16 11:07:44', 4, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000026', '', 'MixMonitor', '/data/88888888/voice/2033393362364674048.wav,r(/data/88888888/voice/user_203339', NULL, NULL, NULL, '2026-03-16 12:02:02', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-00000001', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-16 20:39:48', 6, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000004', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 09:18:18', 4, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000006', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 09:52:12', 3, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-00000008', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 09:58:43', 3, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-00000009', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 10:02:33', 5, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-0000000a', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 10:34:13', 10, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000000c', '', 'StopMixMonitor', '0x790110006250', NULL, NULL, NULL, '2026-03-17 10:34:23', 18, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-0000000d', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 10:36:29', 19, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13146611668', 'robot', 'outbound-dialer', '\"\" <13146611668>', 'PJSIP/88888888-0000000e', '', 'StopMixMonitor', '0x79010c004890', NULL, NULL, NULL, '2026-03-17 10:36:49', 4, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-0000000f', '', 'StopMixMonitor', '0x790118039c20', NULL, NULL, NULL, '2026-03-17 10:40:59', 13, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000010', '', 'StopMixMonitor', '0x7900a0000dc0', NULL, NULL, NULL, '2026-03-17 10:42:07', 15, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000011', '', 'StopMixMonitor', '0x7900ac008eb0', NULL, NULL, NULL, '2026-03-17 10:44:27', 18, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000012', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 11:00:16', 19, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000013', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 11:11:54', 13, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000014', '', 'MixMonitor', '/data/robot/voice/2033744800513155072.wav,r(/data/robot/voice/user_203374480051', NULL, NULL, NULL, '2026-03-17 11:17:19', 80, 77, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000000', '', 'AGI', 'agi://wf784925.natappfree.cc:4551/call.agi?type=2', NULL, NULL, NULL, '2026-03-17 11:32:30', 36, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000000', '', 'MixMonitor', '/data/robot/voice/2033751728135995392.wav,r(/data/robot/voice/user_203375172813', NULL, NULL, NULL, '2026-03-17 11:45:07', 15393, 15389, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000001', '', 'MixMonitor', '/data/robot/voice/2033816455910428672.wav,r(/data/robot/voice/user_203381645591', NULL, NULL, NULL, '2026-03-17 16:02:20', 830, 827, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000002', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 16:16:41', 22, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000003', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-17 16:18:00', 24, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000004', '', 'StopMixMonitor', '0x7605ec01e990', NULL, NULL, NULL, '2026-03-17 16:49:41', 69, 66, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x7605e8009470', NULL, NULL, NULL, '2026-03-17 16:56:21', 20, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000006', '', 'StopMixMonitor', '0x7605e80095e0', NULL, NULL, NULL, '2026-03-17 17:07:32', 45, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000008', '', 'MixMonitor', '/data/robot/voice/2033835994178084864.wav,r(/data/robot/voice/user_203383599417', NULL, NULL, NULL, '2026-03-17 17:20:18', 170, 167, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15848476874', 'robot', 'outbound-dialer', '\"\" <15848476874>', 'PJSIP/88888888-00000009', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-17 17:21:38', 95, 91, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15848476874', 'robot', 'outbound-dialer', '\"\" <15848476874>', 'PJSIP/88888888-0000000b', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-17 17:25:09', 67, 58, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000000a', '', 'MixMonitor', '/data/robot/voice/2033836849224642560.wav,r(/data/robot/voice/user_203383684922', NULL, NULL, NULL, '2026-03-17 17:23:49', 565, 562, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719046', 'robot', 'outbound-dialer', '\"\" <15164719046>', 'PJSIP/88888888-0000000e', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-17 17:35:04', 50, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000000f', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-17 17:37:04', 155, 152, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-00000010', '', 'StopMixMonitor', '0x7605c4011b30', NULL, NULL, NULL, '2026-03-17 17:44:44', 18, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719046', 'robot', 'outbound-dialer', '\"\" <15164719046>', 'PJSIP/99999999-00000012', '', 'StopMixMonitor', '0x7605740097f0', NULL, NULL, NULL, '2026-03-17 18:17:05', 26, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000000d', '', 'MixMonitor', '/data/robot/voice/2033839498598699008.wav,r(/data/robot/voice/user_203383949859', NULL, NULL, NULL, '2026-03-17 17:33:54', 15543, 15540, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000013', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-17 23:15:46', 71, 63, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000014', '', 'StopMixMonitor', '0x7605f4007110', NULL, NULL, NULL, '2026-03-17 23:23:26', 30, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000016', '', 'StopMixMonitor', '0x7605f4009e70', NULL, NULL, NULL, '2026-03-17 23:25:56', 34, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000015', '', 'MixMonitor', '/data/robot/voice/2033927694464475136.wav,r(/data/robot/voice/user_203392769446', NULL, NULL, NULL, '2026-03-17 23:24:56', 232, 229, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000017', '', 'StopMixMonitor', '0x760578007090', NULL, NULL, NULL, '2026-03-17 23:29:17', 37, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000018', '', 'StopMixMonitor', '0x76057802b160', NULL, NULL, NULL, '2026-03-17 23:30:47', 40, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000019', '', 'StopMixMonitor', '0x7605e0017040', NULL, NULL, NULL, '2026-03-17 23:31:47', 28, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001d', '', 'StopMixMonitor', '0x760554010dd0', NULL, NULL, NULL, '2026-03-18 00:25:18', 70, 67, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001b', '', 'MixMonitor', '/data/robot/voice/2033932582812536832.wav,r(/data/robot/voice/user_203393258281', NULL, NULL, NULL, '2026-03-17 23:43:57', 36894, 36889, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001c', '', 'MixMonitor', '/data/robot/voice/2033933585213444096.wav,r(/data/robot/voice/user_203393358521', NULL, NULL, NULL, '2026-03-17 23:47:47', 36664, 36661, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001a', '', 'MixMonitor', '/data/robot/voice/2033929572216623104.wav,r(/data/robot/voice/user_203392957221', NULL, NULL, NULL, '2026-03-17 23:32:27', 37584, 37582, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001f', '', 'MixMonitor', '/data/robot/voice/2034096917308403712.wav,r(/data/robot/voice/user_203409691730', NULL, NULL, NULL, '2026-03-18 10:36:27', 297, 293, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000021', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-18 10:42:34', 25, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000022', '', 'MixMonitor', '/data/robot/voice/2034100936055648256.wav,r(/data/robot/voice/user_203410093605', NULL, NULL, NULL, '2026-03-18 10:53:07', 177, 174, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000023', '', 'MixMonitor', '/data/robot/voice/2034101827512979456.wav,r(/data/robot/voice/user_203410182751', NULL, NULL, NULL, '2026-03-18 10:56:35', 463, 461, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000024', '', 'StopMixMonitor', '0x76057803d8e0', NULL, NULL, NULL, '2026-03-18 11:04:53', 22, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000025', '', 'StopMixMonitor', '0x7605e8001430', NULL, NULL, NULL, '2026-03-18 11:06:13', 134, 131, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000026', '', 'MixMonitor', '/data/robot/voice/2034106506263302144.wav,r(/data/robot/voice/user_203410650626', NULL, NULL, NULL, '2026-03-18 11:15:25', 1334, 1331, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000027', '', 'StopMixMonitor', '0x760584026b20', NULL, NULL, NULL, '2026-03-18 11:51:13', 21, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000028', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-18 11:52:23', 21, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000002b', '', 'MixMonitor', '/data/robot/voice/2034165786026872832.wav,r(/data/robot/voice/user_203416578602', NULL, NULL, NULL, '2026-03-18 15:11:14', 16, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000029', '', 'MixMonitor', '/data/robot/voice/2034165017219338240.wav,r(/data/robot/voice/user_203416501721', NULL, NULL, NULL, '2026-03-18 15:08:06', 20, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000002a', '', 'MixMonitor', '/data/robot/voice/2034165593000808448.wav,r(/data/robot/voice/user_203416559300', NULL, NULL, NULL, '2026-03-18 15:10:06', 38, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000000', '', 'MixMonitor', '/data/robot/recording_20260318152244.wav,i(mixMonitorId)', NULL, NULL, NULL, '2026-03-18 15:21:06', 98, 96, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000002', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-18 15:28:14', 3, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000003', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-18 15:31:03', 2, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x7ca804005d00', NULL, NULL, NULL, '2026-03-18 15:36:35', 34, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000001', '', 'MixMonitor', '/data/15011071226/voice/2034173838679515136.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 15:42:59', 62, 59, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7ca87400aeb0', NULL, NULL, NULL, '2026-03-18 15:44:31', 78, 70, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x7ca804006300', NULL, NULL, NULL, '2026-03-18 15:51:51', 57, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000004', '', 'MixMonitor', '/data/15011071226/voice/2034181062634184704.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 16:11:42', 221, 218, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x7ca8040109f0', NULL, NULL, NULL, '2026-03-18 16:15:53', 26, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-00000006', '', 'StopMixMonitor', '0x7ca804007a10', NULL, NULL, NULL, '2026-03-18 16:59:34', 30, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/88888888-00000007', '', 'StopMixMonitor', '0x7ca874008710', NULL, NULL, NULL, '2026-03-18 17:02:25', 41, 38, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000008', '', 'AGI', 'agi://localhost/call.agi?type=1', NULL, NULL, NULL, '2026-03-18 17:21:20', 49, 49, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719046', 'robot', 'outbound-dialer', '\"\" <15164719046>', 'PJSIP/99999999-0000000c', '', 'StopMixMonitor', '0x7ca7f8015780', NULL, NULL, NULL, '2026-03-18 17:31:35', 32, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '11111', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'MixMonitor', '/data/99999999/voice/2034205097346641920.wav,r(/data/99999999/voice/user_203420', NULL, NULL, NULL, '2026-03-18 17:47:11', 501, 501, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000009', '', 'MixMonitor', '/data/88888888/voice/2034199231708966912.wav,r(/data/88888888/voice/user_203419', NULL, NULL, NULL, '2026-03-18 17:24:12', 1881, 1881, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '0855554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000f', '', 'MixMonitor', '/data/99999999/voice/2034206817824976896.wav,r(/data/99999999/voice/user_203420', NULL, NULL, NULL, '2026-03-18 17:53:53', 100, 99, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '158', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'MixMonitor', '/data/99999999/voice/2034206464052211712.wav,r(/data/99999999/voice/user_203420', NULL, NULL, NULL, '2026-03-18 17:51:47', 226, 225, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '889444', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000012', '', 'StopMixMonitor', '0x652a08d3e1d0', NULL, NULL, NULL, '2026-03-18 18:01:44', 61, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000013', '', 'StopMixMonitor', '0x7ca82000c990', NULL, NULL, NULL, '2026-03-18 18:18:14', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000018', '', 'AGI', 'agi://localhost/call.agi?type=1', NULL, NULL, NULL, '2026-03-18 18:23:54', 53, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001a', '', 'MixMonitor', '/data/15011071226/voice/2034226420793942016.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 19:12:05', 461, 457, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000016', '', 'MixMonitor', '/data/88888888/voice/2034213495702233088.wav,r(/data/88888888/voice/user_203421', NULL, NULL, NULL, '2026-03-18 18:19:57', 3590, 3589, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000015', '', 'MixMonitor', '/data/88888888/voice/2034213209759752192.wav,r(/data/88888888/voice/user_203421', NULL, NULL, NULL, '2026-03-18 18:19:47', 3599, 3598, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000017', '', 'MixMonitor', '/data/88888888/voice/2034214192795557888.wav,r(/data/88888888/voice/user_203421', NULL, NULL, NULL, '2026-03-18 18:23:19', 3387, 3387, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '779794', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000011', '', 'MixMonitor', '/data/99999999/voice/2034207942275964928.wav,r(/data/99999999/voice/user_203420', NULL, NULL, NULL, '2026-03-18 17:58:22', 4884, 4884, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000010', '', 'MixMonitor', '/data/99999999/voice/2034207453492748288.wav,r(/data/99999999/voice/user_203420', NULL, NULL, NULL, '2026-03-18 17:56:00', 5027, 5026, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '99999999', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000014', '', 'MixMonitor', '/data/88888888/voice/2034213067681898496.wav,r(/data/88888888/voice/user_203421', NULL, NULL, NULL, '2026-03-18 18:18:54', 3652, 3652, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001c', '', 'MixMonitor', '/data/15011071226/voice/2034228549503836160.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 19:20:46', 423, 421, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001d', '', 'MixMonitor', '/data/15011071226/voice/2034230518419218432.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 19:28:30', 266, 262, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000021', '', 'MixMonitor', '/data/15011071226/voice/2034232342605873152.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 19:35:46', 392, 389, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001f', '', 'MixMonitor', '/data/15011071226/voice/2034231899997749248.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 19:34:06', 492, 490, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000024', '', 'StopMixMonitor', '0x7ca7ac013c90', NULL, NULL, NULL, '2026-03-18 19:44:19', 14, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000025', '', 'StopMixMonitor', '0x7ca7c8028680', NULL, NULL, NULL, '2026-03-18 19:47:49', 22, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15848476874', 'robot', 'outbound-dialer', '\"\" <15848476874>', 'PJSIP/99999999-00000026', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-18 19:48:09', 20, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000027', '', 'StopMixMonitor', '0x7ca7ec036be0', NULL, NULL, NULL, '2026-03-18 19:51:09', 23, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719046', 'robot', 'outbound-dialer', '\"\" <15164719046>', 'PJSIP/99999999-00000028', '', 'StopMixMonitor', '0x7ca804032ad0', NULL, NULL, NULL, '2026-03-18 20:22:00', 28, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15848476874', 'robot', 'outbound-dialer', '\"\" <15848476874>', 'PJSIP/99999999-00000029', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-18 20:44:10', 25, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15848476874', 'robot', 'outbound-dialer', '\"\" <15848476874>', 'PJSIP/99999999-0000002a', '', 'StopMixMonitor', '0x7ca83c009290', NULL, NULL, NULL, '2026-03-18 20:48:10', 18, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000002b', '', 'StopMixMonitor', '0x7ca804031f00', NULL, NULL, NULL, '2026-03-18 20:49:40', 23, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011112222', 'robot', 'outbound-dialer', '\"\" <15011112222>', 'PJSIP/99999999-0000002c', '', 'StopMixMonitor', '0x7ca86000e6b0', NULL, NULL, NULL, '2026-03-18 20:57:00', 50, 44, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011113333', 'robot', 'outbound-dialer', '\"\" <15011113333>', 'PJSIP/99999999-0000002d', '', 'StopMixMonitor', '0x7ca81402fd80', NULL, NULL, NULL, '2026-03-18 20:59:00', 30, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011114444', 'robot', 'outbound-dialer', '\"\" <15011114444>', 'PJSIP/99999999-0000002e', '', 'StopMixMonitor', '0x7ca880017060', NULL, NULL, NULL, '2026-03-18 21:00:50', 38, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011115555', 'robot', 'outbound-dialer', '\"\" <15011115555>', 'PJSIP/99999999-0000002f', '', 'StopMixMonitor', '0x7ca87800dfe0', NULL, NULL, NULL, '2026-03-18 21:02:30', 39, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15848476874', 'robot', 'outbound-dialer', '\"\" <15848476874>', 'PJSIP/99999999-00000030', '', 'StopMixMonitor', '0x652a0894c3e0', NULL, NULL, NULL, '2026-03-18 21:07:11', 33, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000022', '', 'MixMonitor', '/data/15011071226/voice/2034234111947870208.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-18 19:42:49', 6149, 6144, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719046', 'robot', 'outbound-dialer', '\"\" <15164719046>', 'PJSIP/99999999-00000031', '', 'MixMonitor', '/data/15164719046/voice/2034257173426638848.wav,r(/data/15164719046/voice/user_', NULL, NULL, NULL, '2026-03-18 21:14:21', 657, 650, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719077', 'robot', 'outbound-dialer', '\"\" <15164719077>', 'PJSIP/99999999-00000035', '', 'MixMonitor', '/data/15164719077/voice/2034258334196076544.wav,r(/data/15164719077/voice/user_', NULL, NULL, NULL, '2026-03-18 21:19:01', 377, 372, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719077', 'robot', 'outbound-dialer', '\"\" <15164719077>', 'PJSIP/99999999-00000034', '', 'MixMonitor', '/data/15164719077/voice/2034258225827844096.wav,r(/data/15164719077/voice/user_', NULL, NULL, NULL, '2026-03-18 21:18:41', 397, 393, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13911111111', 'robot', 'outbound-dialer', '\"\" <13911111111>', 'PJSIP/99999999-00000036', '', 'StopMixMonitor', '0x7ca874013c00', NULL, NULL, NULL, '2026-03-18 21:25:48', 57, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011110000', 'robot', 'outbound-dialer', '\"\" <15011110000>', 'PJSIP/99999999-00000038', '', 'StopMixMonitor', '0x7ca87404a1c0', NULL, NULL, NULL, '2026-03-18 21:26:46', 34, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15164719046', 'robot', 'outbound-dialer', '\"\" <15164719046>', 'PJSIP/99999999-00000039', '', 'StopMixMonitor', '0x7ca8040305a0', NULL, NULL, NULL, '2026-03-18 21:31:58', 45, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13911110000', 'robot', 'outbound-dialer', '\"\" <13911110000>', 'PJSIP/99999999-0000003a', '', 'StopMixMonitor', '0x7ca81401f920', NULL, NULL, NULL, '2026-03-18 21:35:28', 35, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13911111234', 'robot', 'outbound-dialer', '\"\" <13911111234>', 'PJSIP/99999999-0000003b', '', 'StopMixMonitor', '0x7ca874045860', NULL, NULL, NULL, '2026-03-18 21:36:48', 27, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000042', '', 'StopMixMonitor', '0x7ca7e40079c0', NULL, NULL, NULL, '2026-03-18 21:45:18', 58, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000043', '', 'StopMixMonitor', '0x7ca7e401af30', NULL, NULL, NULL, '2026-03-18 21:47:08', 32, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000044', '', 'StopMixMonitor', '0x7ca884004930', NULL, NULL, NULL, '2026-03-18 21:56:39', 39, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '13112341234', 'robot', 'outbound-dialer', '\"\" <13112341234>', 'PJSIP/99999999-00000045', '', 'StopMixMonitor', '0x7ca878011eb0', NULL, NULL, NULL, '2026-03-18 22:31:54', 38, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011992211', 'robot', 'outbound-dialer', '\"\" <15011992211>', 'PJSIP/99999999-00000046', '', 'StopMixMonitor', '0x7ca87400e930', NULL, NULL, NULL, '2026-03-18 22:33:14', 25, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000004b', '', 'StopMixMonitor', '0x7ca87404b8e0', NULL, NULL, NULL, '2026-03-19 11:57:17', 40, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000004e', '', 'StopMixMonitor', '0x7ca798001b50', NULL, NULL, NULL, '2026-03-19 12:00:37', 108, 105, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15848476874', 'robot', 'outbound-dialer', '\"\" <15848476874>', 'PJSIP/99999999-0000004a', '', 'MixMonitor', '/data/15848476874/voice/2034464330638049280.wav,r(/data/15848476874/voice/user_', NULL, NULL, NULL, '2026-03-19 10:57:27', 3908, 3901, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000047', '', 'MixMonitor', '/data/15011071226/voice/2034464269095026688.wav,r(/data/15011071226/voice/user_', NULL, NULL, NULL, '2026-03-19 10:57:06', 3929, 3925, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004f', '', 'MixMonitor', '/data/99999999/voice/2034538839902699520.wav,r(/data/99999999/voice/user_203453', NULL, NULL, NULL, '2026-03-19 15:53:47', 88065, 88064, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000051', 'PJSIP/88888888-00000052', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-21 21:27:26', 15, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000053', 'PJSIP/88888888-00000054', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-21 21:30:41', 11, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000055', 'PJSIP/88888888-00000056', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-21 21:49:20', 5, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000057', 'PJSIP/88888888-00000058', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-21 21:49:35', 27, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000059', '', 'MixMonitor', '/data/1001/voice/2035353483571560448.wav,r(/data/1001/voice/user_20353534835715', NULL, NULL, NULL, '2026-03-21 21:50:52', 413, 413, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '58888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000050', '', 'MixMonitor', '/data/99999999/voice/2034912497020108800.wav,r(/data/99999999/voice/user_203491', NULL, NULL, NULL, '2026-03-20 16:38:30', 105555, 105554, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000005a', '', 'MixMonitor', '/data/1001/voice/2035355475723313152.wav,r(/data/1001/voice/user_20353554757233', NULL, NULL, NULL, '2026-03-21 21:58:40', 464, 463, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000005b', '', 'StopMixMonitor', '0x7ca87c00c850', NULL, NULL, NULL, '2026-03-21 22:07:59', 4, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000000', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-22 21:24:29', 91, 87, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000001', '', 'StopMixMonitor', '0x773c28004980', NULL, NULL, NULL, '2026-03-22 21:37:39', 48, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000002', '', 'StopMixMonitor', '0x773bbc020c00', NULL, NULL, NULL, '2026-03-22 21:38:59', 35, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000003', '', 'StopMixMonitor', '0x773bb80072a0', NULL, NULL, NULL, '2026-03-22 21:40:39', 41, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000004', '', 'StopMixMonitor', '0x773c1c008e80', NULL, NULL, NULL, '2026-03-22 21:47:30', 57, 55, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x773bb0008000', NULL, NULL, NULL, '2026-03-22 21:49:50', 33, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000006', '', 'StopMixMonitor', '0x773bb00063f0', NULL, NULL, NULL, '2026-03-22 21:50:40', 11, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000007', '', 'StopMixMonitor', '0x773c1800a3d0', NULL, NULL, NULL, '2026-03-22 21:57:50', 16, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000008', '', 'StopMixMonitor', '0x773c1800cd60', NULL, NULL, NULL, '2026-03-22 21:58:20', 56, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '18612206161', 'robot', 'outbound-dialer', '\"\" <18612206161>', 'PJSIP/88888888-00000009', '', 'StopMixMonitor', '0x773bb4001e40', NULL, NULL, NULL, '2026-03-22 22:09:49', 32, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000010', '', 'StopMixMonitor', '0x773bb4010190', NULL, NULL, NULL, '2026-03-22 22:16:59', 16, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000012', '', 'StopMixMonitor', '0x773bbc024fe0', NULL, NULL, NULL, '2026-03-23 12:13:12', 61, 57, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000013', '', 'StopMixMonitor', '0x773c1c016350', NULL, NULL, NULL, '2026-03-23 12:17:32', 31, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000014', '', 'StopMixMonitor', '0x773bb400e4c0', NULL, NULL, NULL, '2026-03-23 12:20:22', 42, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000015', '', 'StopMixMonitor', '0x773bb4005ec0', NULL, NULL, NULL, '2026-03-23 12:22:02', 18, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000016', '', 'StopMixMonitor', '0x773bb4054a70', NULL, NULL, NULL, '2026-03-23 12:22:52', 43, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000017', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-23 12:24:02', 35, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000018', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-23 12:24:52', 31, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-00000019', '', 'StopMixMonitor', '0x773bb400d9b0', NULL, NULL, NULL, '2026-03-23 12:25:32', 16, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001a', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-23 12:26:22', 70, 65, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001b', '', 'StopMixMonitor', '0x773bb4058000', NULL, NULL, NULL, '2026-03-23 12:31:32', 19, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001c', '', 'StopMixMonitor', '0x773bb800b5c0', NULL, NULL, NULL, '2026-03-23 12:32:02', 19, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/88888888-0000001d', '', 'StopMixMonitor', '0x773c180157f0', NULL, NULL, NULL, '2026-03-23 12:32:42', 32, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000001e', 'PJSIP/88888888-0000001f', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-26 00:16:22', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000020', 'PJSIP/88888888-00000021', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-26 00:16:28', 0, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011081227', 'robot', 'outbound-dialer', '\"\" <15011081227>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x775b64012cc0', NULL, NULL, NULL, '2026-03-26 16:29:42', 37, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011081227', 'robot', 'outbound-dialer', '\"\" <15011081227>', 'PJSIP/99999999-00000002', '', 'AGI', 'agi://127.0.0.1/call.agi?type=2', NULL, NULL, NULL, '2026-03-26 16:31:32', 22, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011081227', 'robot', 'outbound-dialer', '\"\" <15011081227>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x775b58006120', NULL, NULL, NULL, '2026-03-26 16:33:02', 41, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000004', '', 'StopMixMonitor', '0x775b6c0081c0', NULL, NULL, NULL, '2026-03-26 16:43:52', 34, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x775bd8013980', NULL, NULL, NULL, '2026-03-26 16:44:52', 59, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000006', '', 'StopMixMonitor', '0x775b6c0011b0', NULL, NULL, NULL, '2026-03-26 23:30:13', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000007', 'PJSIP/88888888-00000008', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-26 23:30:16', 9, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000009', 'PJSIP/88888888-0000000a', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-26 23:30:34', 7, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000000b', '', 'StopMixMonitor', '0x775b64002f20', NULL, NULL, NULL, '2026-03-26 23:30:42', 3, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000000c', 'PJSIP/88888888-0000000d', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-26 23:30:48', 4, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8888', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000000e', 'PJSIP/88888888-0000000f', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-26 23:31:33', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000010', '', 'StopMixMonitor', '0x775b60001ed0', NULL, NULL, NULL, '2026-03-26 23:31:39', 3, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000011', '', 'StopMixMonitor', '0x775b6c004e50', NULL, NULL, NULL, '2026-03-26 23:41:48', 2, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000012', '', 'StopMixMonitor', '0x775b6c00aff0', NULL, NULL, NULL, '2026-03-26 23:42:16', 3, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000013', '', 'StopMixMonitor', '0x775b6c006180', NULL, NULL, NULL, '2026-03-27 00:38:09', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000014', '', 'StopMixMonitor', '0x775bd00303d0', NULL, NULL, NULL, '2026-03-27 00:38:18', 2, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000015', '', 'StopMixMonitor', '0x775b68012980', NULL, NULL, NULL, '2026-03-27 00:39:10', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000016', '', 'StopMixMonitor', '0x775bd0010740', NULL, NULL, NULL, '2026-03-27 00:39:27', 3, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000017', '', 'StopMixMonitor', '0x775bd000f490', NULL, NULL, NULL, '2026-03-27 23:46:39', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000018', '', 'StopMixMonitor', '0x775b6002c3e0', NULL, NULL, NULL, '2026-03-27 23:48:11', 3, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '99999', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000019', '', 'StopMixMonitor', '0x775bd000da50', NULL, NULL, NULL, '2026-03-27 23:56:13', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000000', 'PJSIP/1001-00000001', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 00:39:23', 6, 0, '4', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000000', 'PJSIP/1001-00000001', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 00:55:08', 9, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000000', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 00:55:17', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000002', 'PJSIP/88888888-00000003', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 00:55:43', 10, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000002', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 00:55:54', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000004', 'PJSIP/1001-00000005', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 00:56:49', 4, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000006', 'PJSIP/1001-00000007', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:02:24', 12, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000006', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 01:02:36', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000008', 'PJSIP/88888888-00000009', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:02:44', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '100', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000000a', '', 'StopMixMonitor', '0x79bc24001710', NULL, NULL, NULL, '2026-03-28 01:03:44', 3, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000000b', 'PJSIP/1001-0000000c', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:03:54', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000000d', 'PJSIP/1001-0000000e', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:10:36', 14, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000000d', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 01:10:50', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000000f', 'PJSIP/88888888-00000010', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:11:04', 8, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000011', 'PJSIP/88888888-00000012', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:11:16', 10, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000011', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 01:11:26', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000013', 'PJSIP/1001-00000014', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:11:34', 8, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000013', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 01:11:43', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000015', 'PJSIP/88888888-00000016', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:11:45', 5, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000017', 'PJSIP/88888888-00000018', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:12:15', 2, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000019', 'PJSIP/1001-0000001a', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:17:03', 11, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000019', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 01:17:15', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000001b', 'PJSIP/88888888-0000001c', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:17:18', 9, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000001d', 'PJSIP/88888888-0000001e', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:17:35', 7, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000001f', 'PJSIP/1001-00000020', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:17:57', 10, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000001f', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 01:18:07', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000021', 'PJSIP/88888888-00000022', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:18:11', 2, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000023', 'PJSIP/1001-00000024', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:18:53', 10, 0, '4', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000025', 'PJSIP/88888888-00000026', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:19:08', 0, 0, '4', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000027', 'PJSIP/88888888-00000028', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:19:19', 6, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000029', 'PJSIP/1001-0000002a', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:23:37', 2, 0, '4', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002b', 'PJSIP/1001-0000002c', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-03-28 01:24:11', 10, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '1001', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002b', '', 'Hangup', '', NULL, NULL, NULL, '2026-03-28 01:24:22', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000002d', 'PJSIP/88888888-0000002e', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:24:26', 6, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000002f', 'PJSIP/88888888-00000030', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:24:37', 16, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8855', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000031', 'PJSIP/88888888-00000032', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:48:56', 6, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '56655', '56655', 'outbound-dialer', '\"test\" <56655>', 'PJSIP/1001-00000033', 'PJSIP/88888888-00000034', 'Dial', 'PJSIP/56655@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:50:26', 12, 4, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', '15011071226', 'outbound-dialer', '\"test\" <15011071226>', 'PJSIP/1001-00000035', 'PJSIP/88888888-00000036', 'Dial', 'PJSIP/15011071226@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:52:00', 9, 4, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', '15011071226', 'outbound-dialer', '\"test\" <15011071226>', 'PJSIP/1001-00000039', 'PJSIP/88888888-0000003a', 'Dial', 'PJSIP/15011071226@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:53:00', 6, 3, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '15011071226', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000003c', 'PJSIP/88888888-0000003d', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:53:32', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999', '99999', 'outbound-dialer', '\"test\" <99999>', 'PJSIP/1001-0000003e', '', 'StopMixMonitor', '0x79bc24003fd0', NULL, NULL, NULL, '2026-03-28 01:54:23', 6, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '123456', '123456', 'outbound-dialer', '\"test\" <123456>', 'PJSIP/1001-0000003f', 'PJSIP/99999999-00000040', 'Dial', 'PJSIP/123456@99999999,30,g', NULL, NULL, NULL, '2026-03-28 01:55:17', 15, 9, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000041', 'PJSIP/88888888-00000042', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:55:54', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1258', '1258', 'outbound-dialer', '\"test\" <1258>', 'PJSIP/1001-00000043', 'PJSIP/99999999-00000044', 'Dial', 'PJSIP/1258@99999999,30,g', NULL, NULL, NULL, '2026-03-28 01:56:42', 4, 2, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000045', 'PJSIP/88888888-00000046', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:56:53', 7, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '15011071226', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000047', 'PJSIP/88888888-00000048', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:57:03', 14, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '15011071226', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000004a', 'PJSIP/88888888-0000004b', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:57:29', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '15011071226', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000004c', 'PJSIP/88888888-0000004d', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:57:32', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000004e', 'PJSIP/88888888-0000004f', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 01:59:37', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '123456', '123456', 'outbound-dialer', '\"test\" <123456>', 'PJSIP/1001-00000050', 'PJSIP/99999999-00000051', 'Dial', 'PJSIP/123456@99999999,30,g', NULL, NULL, NULL, '2026-03-28 01:59:47', 18, 15, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-00000052', 'PJSIP/88888888-00000053', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:00:19', 8, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '123456', '123456', 'outbound-dialer', '\"test\" <123456>', 'PJSIP/1001-00000054', 'PJSIP/99999999-00000055', 'Dial', 'PJSIP/123456@99999999,30,g', NULL, NULL, NULL, '2026-03-28 02:00:45', 7, 5, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '123456', '123456', 'outbound-dialer', '\"test\" <123456>', 'PJSIP/1001-00000056', 'PJSIP/99999999-00000057', 'Dial', 'PJSIP/123456@99999999,30,g', NULL, NULL, NULL, '2026-03-28 02:01:00', 5, 3, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '123456', '123456', 'outbound-dialer', '\"test\" <123456>', 'PJSIP/1001-00000058', 'PJSIP/99999999-00000059', 'Dial', 'PJSIP/123456@99999999,30,g', NULL, NULL, NULL, '2026-03-28 02:03:36', 8, 2, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '123456', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000005a', 'PJSIP/88888888-0000005b', 'Dial', 'PJSIP/1001@88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:04:57', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '12345678', 'outbound-dialer', '\"1001\" <1001>', 'PJSIP/1001-0000005c', 'PJSIP/88888888-0000005d', 'Dial', 'PJSIP/88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:05:33', 1, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '12345678', 'outbound-dialer', '\"test\" <12345678>', 'PJSIP/1001-0000005e', 'PJSIP/88888888-0000005f', 'Dial', 'PJSIP/88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:05:55', 13, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '12345678', 'outbound-dialer', '\"test\" <12345678>', 'PJSIP/1001-00000060', 'PJSIP/88888888-00000061', 'Dial', 'PJSIP/88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:30:58', 15, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '12345678', 'outbound-dialer', '\"test\" <12345678>', 'PJSIP/1001-00000065', 'PJSIP/88888888-00000066', 'Dial', 'PJSIP/88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:32:59', 12, 9, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '12345678', 'outbound-dialer', '\"test\" <12345678>', 'PJSIP/1001-00000067', 'PJSIP/88888888-00000068', 'Dial', 'PJSIP/88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:34:18', 3, 1, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '12345678', 'outbound-dialer', '\"test\" <12345678>', 'PJSIP/1001-00000069', 'PJSIP/88888888-0000006a', 'Dial', 'PJSIP/88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:34:52', 5, 2, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12345678', '12345678', 'outbound-dialer', '\"test\" <12345678>', 'PJSIP/1001-0000006b', 'PJSIP/88888888-0000006c', 'Dial', 'PJSIP/88888888,30,g', NULL, NULL, NULL, '2026-03-28 02:35:30', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '15082200708', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000007b', 'PJSIP/88888888-0000007c', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-01 03:43:44', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '019218332191', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000007d', 'PJSIP/88888888-0000007e', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-01 03:43:55', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '0015082200708', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000000', 'PJSIP/88888888-00000001', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-10 23:10:46', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '008615082200708', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000002', 'PJSIP/88888888-00000003', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-10 23:11:22', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '17713958362', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000004', 'PJSIP/88888888-00000005', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-10 23:11:58', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '017713958362', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000006', 'PJSIP/88888888-00000007', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-10 23:12:37', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '07740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000008', 'PJSIP/88888888-00000009', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-11 06:09:59', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000000a', 'PJSIP/88888888-0000000b', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-11 06:10:00', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '07740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000000c', 'PJSIP/88888888-0000000d', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-11 06:11:26', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000000e', 'PJSIP/88888888-0000000f', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-11 06:11:26', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '0017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000010', 'PJSIP/88888888-00000011', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-11 06:11:27', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '1085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000012', 'PJSIP/88888888-00000013', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:16:19', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '01085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000014', 'PJSIP/88888888-00000015', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:17:04', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '001085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000016', 'PJSIP/88888888-00000017', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:17:47', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '0001085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000018', 'PJSIP/88888888-00000019', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:18:33', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '00001085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000001a', 'PJSIP/88888888-0000001b', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:19:17', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '000001085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000001c', 'PJSIP/88888888-0000001d', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:20:02', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '0000001085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000001e', 'PJSIP/88888888-0000001f', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:20:47', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '00000001085316555', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000020', 'PJSIP/88888888-00000021', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-16 07:21:32', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '17740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000022', 'PJSIP/88888888-00000023', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-19 11:40:01', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '0017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000024', 'PJSIP/88888888-00000025', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-19 11:40:39', 13, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '0017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000026', 'PJSIP/88888888-00000027', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-19 11:40:58', 3, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '17740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000028', 'PJSIP/88888888-00000029', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-04-19 20:31:06', 13, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '17740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000002a', 'PJSIP/88888888-0000002b', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-05-03 04:39:43', 14, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000002c', 'PJSIP/88888888-0000002d', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-05-03 04:40:00', 17, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '17740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-0000002e', 'PJSIP/88888888-0000002f', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-05-04 02:20:38', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000030', 'PJSIP/88888888-00000031', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-05-04 02:20:45', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '9017740928873', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000032', 'PJSIP/88888888-00000033', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-05-04 02:20:50', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '0983384533', 'outbound-dialer', '\"\" <1002>', 'PJSIP/1002-00000034', 'PJSIP/88888888-00000035', 'Dial', 'PJSIP/1002@88888888,30,g', NULL, NULL, NULL, '2026-05-04 02:20:50', 30, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x70fa18006490', NULL, NULL, NULL, '2026-06-11 10:37:02', 40, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x70fa20016030', NULL, NULL, NULL, '2026-06-11 10:41:06', 18, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x70fa18005a90', NULL, NULL, NULL, '2026-06-11 10:44:13', 17, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x70fa90013af0', NULL, NULL, NULL, '2026-06-11 11:14:31', 39, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'StopMixMonitor', '0x70fa10000e60', NULL, NULL, NULL, '2026-06-11 11:15:36', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x70fa180037a0', NULL, NULL, NULL, '2026-06-11 11:15:59', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'StopMixMonitor', '0x70fa200056c0', NULL, NULL, NULL, '2026-06-11 11:17:20', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x7355d0013e00', NULL, NULL, NULL, '2026-06-12 11:35:03', 38, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-12 11:40:15', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7355d0004970', NULL, NULL, NULL, '2026-06-12 14:45:38', 25, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x7355d0014b60', NULL, NULL, NULL, '2026-06-12 14:59:45', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011221212', 'robot', 'outbound-dialer', '\"\" <15011221212>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x735560029b60', NULL, NULL, NULL, '2026-06-16 15:10:09', 17, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000021', '', 'Hangup', '', NULL, NULL, NULL, '2026-06-22 23:30:30', 7, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000022', '', 'Hangup', '', NULL, NULL, NULL, '2026-06-22 23:37:33', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000023', '', 'StopMixMonitor', '0x73556c035900', NULL, NULL, NULL, '2026-06-22 23:56:08', 63, 62, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000024', '', 'StopMixMonitor', '0x735574002980', NULL, NULL, NULL, '2026-06-23 00:03:21', 78, 78, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000025', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 00:26:50', 31, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000026', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 00:44:49', 26, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000027', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 09:01:51', 33, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000028', '', 'ControlPlayback', '', NULL, NULL, NULL, '2026-06-23 09:05:13', 81, 80, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000029', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 09:06:54', 84, 84, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002a', '', 'StopMixMonitor', '0x73556c004430', NULL, NULL, NULL, '2026-06-23 09:10:35', 86, 86, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002b', '', 'StopMixMonitor', '0x7355e8018f40', NULL, NULL, NULL, '2026-06-23 09:26:08', 52, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002c', '', 'StopMixMonitor', '0x73557000e5b0', NULL, NULL, NULL, '2026-06-23 10:00:34', 98, 98, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002d', '', 'StopMixMonitor', '0x73556c010a30', NULL, NULL, NULL, '2026-06-23 10:08:59', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002e', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 10:10:01', 164, 164, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002f', '', 'StopMixMonitor', '0x7355d0002800', NULL, NULL, NULL, '2026-06-23 11:03:35', 47, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000030', '', 'StopMixMonitor', '0x7355e8022490', NULL, NULL, NULL, '2026-06-23 11:06:34', 83, 82, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000031', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 11:08:41', 40, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000032', '', 'StopMixMonitor', '0x73557000d450', NULL, NULL, NULL, '2026-06-23 11:09:31', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000033', '', 'StopMixMonitor', '0x7355e8016020', NULL, NULL, NULL, '2026-06-23 11:10:36', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000034', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 11:13:32', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000035', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 11:19:05', 79, 79, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000036', '', 'StopMixMonitor', '0x7355700020d0', NULL, NULL, NULL, '2026-06-23 11:25:00', 96, 95, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000037', '', 'StopMixMonitor', '0x7355e8025530', NULL, NULL, NULL, '2026-06-23 15:46:00', 19, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000038', '', 'StopMixMonitor', '0x73557c0344e0', NULL, NULL, NULL, '2026-06-23 15:47:49', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000039', '', 'ControlPlayback', '/data/99999999/voice/AliTtsClient_d2dc331a4348af3af1584f126a5572df', NULL, NULL, NULL, '2026-06-23 15:48:23', 30, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003a', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 16:12:09', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003b', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 16:13:06', 30, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', '', 'StopMixMonitor', '0x735560001a50', NULL, NULL, NULL, '2026-06-23 16:13:46', 72, 71, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003d', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-23 17:11:09', 79, 78, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003e', '', 'StopMixMonitor', '0x735574002570', NULL, NULL, NULL, '2026-06-23 17:12:56', 80, 80, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x7353fc0094c0', NULL, NULL, NULL, '2026-06-25 10:10:14', 17, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x735398006da0', NULL, NULL, NULL, '2026-06-25 10:11:38', 51, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7353640068a0', NULL, NULL, NULL, '2026-06-25 10:22:29', 14, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x735368001a30', NULL, NULL, NULL, '2026-06-25 10:28:28', 29, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'StopMixMonitor', '0x73537c003f00', NULL, NULL, NULL, '2026-06-25 10:32:14', 14, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x7353800050e0', NULL, NULL, NULL, '2026-06-25 10:34:25', 7, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'StopMixMonitor', '0x73539c01a350', NULL, NULL, NULL, '2026-06-25 10:34:39', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'StopMixMonitor', '0x7353a8014320', NULL, NULL, NULL, '2026-06-25 11:10:25', 63, 62, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'StopMixMonitor', '0x7353c000c2e0', NULL, NULL, NULL, '2026-06-25 15:55:19', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'StopMixMonitor', '0x7353a4004b10', NULL, NULL, NULL, '2026-06-25 15:56:01', 66, 66, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'StopMixMonitor', '0x7353a40089a0', NULL, NULL, NULL, '2026-06-25 15:57:26', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'StopMixMonitor', '0x7353e0004650', NULL, NULL, NULL, '2026-06-25 16:00:03', 52, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'StopMixMonitor', '0x73540c0338e0', NULL, NULL, NULL, '2026-06-25 16:01:10', 90, 89, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'ControlPlayback', '/data/99999999/voice/DashScopeTtsClient_f6e682455b7c1fddb1e2b84d8d91fdaa', NULL, NULL, NULL, '2026-06-25 16:32:18', 242, 242, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'ControlPlayback', '/data/99999999/voice/DashScopeTtsClient_9b5707db4a5521a24e4a4ac413345451', NULL, NULL, NULL, '2026-06-25 17:01:09', 158, 158, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000f', '', 'StopMixMonitor', '0x7353a4016370', NULL, NULL, NULL, '2026-06-25 17:11:32', 333, 333, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000010', '', 'StopMixMonitor', '0x735408002650', NULL, NULL, NULL, '2026-06-25 23:12:15', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000011', '', 'StopMixMonitor', '0x7353a4020820', NULL, NULL, NULL, '2026-06-25 23:13:14', 63, 63, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000012', '', 'StopMixMonitor', '0x73539c0183f0', NULL, NULL, NULL, '2026-06-25 23:14:27', 90, 90, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000016', '', 'StopMixMonitor', '0x73539c003050', NULL, NULL, NULL, '2026-06-25 23:52:30', 158, 157, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000017', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-26 00:09:42', 171, 170, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000018', '', 'StopMixMonitor', '0x7353e0006760', NULL, NULL, NULL, '2026-06-26 00:23:19', 186, 186, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000019', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-26 00:26:35', 336, 336, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001a', '', 'StopMixMonitor', '0x73540c034c70', NULL, NULL, NULL, '2026-06-26 00:37:14', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001b', '', 'AGI', 'agi://127.0.0.1:4571/call.agi?type=1', NULL, NULL, NULL, '2026-06-26 00:37:49', 182, 182, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001c', '', 'StopMixMonitor', '0x735330009af0', NULL, NULL, NULL, '2026-06-28 19:02:20', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001d', '', 'StopMixMonitor', '0x7353a0016070', NULL, NULL, NULL, '2026-06-28 19:04:03', 167, 167, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001e', '', 'StopMixMonitor', '0x735348003710', NULL, NULL, NULL, '2026-06-28 19:09:26', 361, 360, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '555555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x7ac088008120', NULL, NULL, NULL, '2026-07-03 18:43:58', 15, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5666', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x7ac088000d20', NULL, NULL, NULL, '2026-07-03 18:44:31', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7ac0100363d0', NULL, NULL, NULL, '2026-07-03 18:45:50', 93, 92, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888794', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'StopMixMonitor', '0x7f55a80018f0', NULL, NULL, NULL, '2026-07-06 10:09:12', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7997', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x7f55ec004b20', NULL, NULL, NULL, '2026-07-06 10:09:58', 52, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'StopMixMonitor', '0x7f55b4008510', NULL, NULL, NULL, '2026-07-06 10:13:12', 42, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '98854', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'StopMixMonitor', '0x7f562c00edf0', NULL, NULL, NULL, '2026-07-06 10:14:33', 61, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AGI', 'agi://localhost:4573/call.agi?type=1', NULL, NULL, NULL, '2026-07-07 01:18:42', 24, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x7fe4c80132f0', NULL, NULL, NULL, '2026-07-07 01:47:37', 14, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7fe4fc0023a0', NULL, NULL, NULL, '2026-07-07 02:38:44', 56, 55, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x7fe4a80024b0', NULL, NULL, NULL, '2026-07-07 02:50:55', 75, 74, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '996868', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'StopMixMonitor', '0x7fe52c002230', NULL, NULL, NULL, '2026-07-07 02:57:03', 74, 73, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x7fe46c003720', NULL, NULL, NULL, '2026-07-07 03:17:01', 24, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'StopMixMonitor', '0x7fe528003220', NULL, NULL, NULL, '2026-07-07 03:19:47', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'StopMixMonitor', '0x7fe550006e60', NULL, NULL, NULL, '2026-07-07 03:20:09', 32, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'StopMixMonitor', '0x7fe4b0001de0', NULL, NULL, NULL, '2026-07-07 03:21:38', 62, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85588', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x7fe810013ed0', NULL, NULL, NULL, '2026-07-07 06:56:52', 29, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '885', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x7fe8640030c0', NULL, NULL, NULL, '2026-07-07 06:58:07', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7fe860009380', NULL, NULL, NULL, '2026-07-07 07:07:02', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x7f23580014f0', NULL, NULL, NULL, '2026-07-07 07:24:30', 36, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x7f23ac005b00', NULL, NULL, NULL, '2026-07-07 07:25:30', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7f2380010670', NULL, NULL, NULL, '2026-07-07 07:52:00', 27, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85452', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x55c3546d0080', NULL, NULL, NULL, '2026-07-07 07:53:39', 87, 86, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8548', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'StopMixMonitor', '0x7f23ac00a0d0', NULL, NULL, NULL, '2026-07-07 07:56:52', 69, 69, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x7f23b4015250', NULL, NULL, NULL, '2026-07-07 08:47:20', 20, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'Hangup', '', NULL, NULL, NULL, '2026-07-07 09:06:32', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'Hangup', '', NULL, NULL, NULL, '2026-07-07 09:34:58', 1, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8588', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'StopMixMonitor', '0x7f23ec003900', NULL, NULL, NULL, '2026-07-07 09:38:45', 23, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'StopMixMonitor', '0x7f2300002bc0', NULL, NULL, NULL, '2026-07-07 09:57:20', 18, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'StopMixMonitor', '0x7f238c00aa40', NULL, NULL, NULL, '2026-07-07 09:59:10', 20, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'StopMixMonitor', '0x7f23b8001ab0', NULL, NULL, NULL, '2026-07-07 10:04:05', 14, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8585', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'ControlPlayback', '', NULL, NULL, NULL, '2026-07-07 10:18:43', 18, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8547', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'StopMixMonitor', '0x7f2368004a70', NULL, NULL, NULL, '2026-07-07 10:20:47', 29, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'StopMixMonitor', '0x7f22e8004d30', NULL, NULL, NULL, '2026-07-07 13:35:20', 17, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8585', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000f', '', 'StopMixMonitor', '0x7f2374002f60', NULL, NULL, NULL, '2026-07-07 13:37:15', 283, 283, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000010', '', 'StopMixMonitor', '0x7f23740089f0', NULL, NULL, NULL, '2026-07-07 13:50:02', 85, 84, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000011', '', 'StopMixMonitor', '0x7f23980043d0', NULL, NULL, NULL, '2026-07-07 14:03:52', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000012', '', 'StopMixMonitor', '0x7f23c40015e0', NULL, NULL, NULL, '2026-07-07 14:04:36', 56, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000013', '', 'StopMixMonitor', '0x7f23280068d0', NULL, NULL, NULL, '2026-07-07 14:06:03', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000014', '', 'StopMixMonitor', '0x7f2358005820', NULL, NULL, NULL, '2026-07-07 14:06:36', 11, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9999', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000015', '', 'StopMixMonitor', '0x7f2380008ab0', NULL, NULL, NULL, '2026-07-07 14:07:02', 37, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55665', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000016', '', 'StopMixMonitor', '0x7f23d80134a0', NULL, NULL, NULL, '2026-07-07 14:08:04', 12, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000017', '', 'StopMixMonitor', '0x7f22f8002140', NULL, NULL, NULL, '2026-07-07 14:08:35', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '777', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000018', '', 'StopMixMonitor', '0x7f2320002530', NULL, NULL, NULL, '2026-07-07 14:08:55', 65, 65, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '58', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000019', '', 'StopMixMonitor', '0x7f2388018a00', NULL, NULL, NULL, '2026-07-12 07:15:20', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '58', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001a', '', 'StopMixMonitor', '0x7f239c002090', NULL, NULL, NULL, '2026-07-12 07:25:36', 24, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '8855', '8855', 'outbound-dialer', '\"test\" <8855>', 'PJSIP/1001-0000001f', '', 'Hangup', '', NULL, NULL, NULL, '2026-07-16 15:12:00', 1, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '6655', '6655', 'outbound-dialer', '\"test\" <6655>', 'PJSIP/1001-00000020', '', 'Hangup', '', NULL, NULL, NULL, '2026-07-16 15:12:07', 5, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1002', '1002', 'outbound-dialer', '\"test\" <1002>', 'PJSIP/1001-00000021', '', 'Hangup', '', NULL, NULL, NULL, '2026-07-16 15:12:39', 2, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '110', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000022', 'PJSIP/1001-00000023', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-07-16 15:26:54', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88885', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000024', '', 'StopMixMonitor', '0x7f237c0090e0', NULL, NULL, NULL, '2026-07-19 14:05:56', 31, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000026', 'PJSIP/1001-00000027', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-07-19 15:38:56', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5445', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000028', '', 'AGI', 'agi://localhost:4573/call.agi?type=1', NULL, NULL, NULL, '2026-07-19 15:43:15', 30, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5566554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000029', '', 'StopMixMonitor', '0x7f23c800e570', NULL, NULL, NULL, '2026-07-21 14:48:54', 43, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9856', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002a', '', 'StopMixMonitor', '0x7f232c00dc80', NULL, NULL, NULL, '2026-07-21 14:50:13', 29, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85566', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002b', '', 'StopMixMonitor', '0x7f235400c080', NULL, NULL, NULL, '2026-07-21 14:59:37', 49, 48, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66666', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002c', '', 'StopMixMonitor', '0x7f23a4001ea0', NULL, NULL, NULL, '2026-07-21 15:00:36', 23, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '654', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002d', '', 'StopMixMonitor', '0x7f23100087e0', NULL, NULL, NULL, '2026-07-21 15:12:00', 33, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002e', '', 'StopMixMonitor', '0x7f23a0001910', NULL, NULL, NULL, '2026-07-21 15:14:00', 54, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '654', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002f', '', 'StopMixMonitor', '0x7f2350001940', NULL, NULL, NULL, '2026-07-21 15:16:42', 53, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '655888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000030', '', 'StopMixMonitor', '0x7f23300109f0', NULL, NULL, NULL, '2026-07-21 15:20:29', 60, 59, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000031', '', 'StopMixMonitor', '0x7f23280021a0', NULL, NULL, NULL, '2026-07-21 15:33:29', 75, 74, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000032', '', 'StopMixMonitor', '0x7f23a4009350', NULL, NULL, NULL, '2026-07-21 15:34:49', 67, 66, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '887788', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000033', '', 'StopMixMonitor', '0x7f22fc003640', NULL, NULL, NULL, '2026-07-21 15:36:01', 58, 57, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000034', '', 'StopMixMonitor', '0x7f2334001bc0', NULL, NULL, NULL, '2026-07-26 11:03:52', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000035', '', 'StopMixMonitor', '0x55c3542ca040', NULL, NULL, NULL, '2026-07-26 11:13:59', 13, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000036', '', 'StopMixMonitor', '0x7f2334011380', NULL, NULL, NULL, '2026-07-26 11:14:55', 14, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000037', '', 'StopMixMonitor', '0x7f2378007210', NULL, NULL, NULL, '2026-07-26 11:16:00', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000038', '', 'StopMixMonitor', '0x7f2374006b40', NULL, NULL, NULL, '2026-07-26 11:47:12', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000039', '', 'StopMixMonitor', '0x7f22e8007160', NULL, NULL, NULL, '2026-07-26 13:53:12', 12, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003a', '', 'StopMixMonitor', '0x7f2324003300', NULL, NULL, NULL, '2026-07-26 14:16:44', 23, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003b', '', 'StopMixMonitor', '0x7f2348005230', NULL, NULL, NULL, '2026-07-26 14:17:20', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', '', 'StopMixMonitor', '0x7f237c034fb0', NULL, NULL, NULL, '2026-07-26 14:17:40', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '42568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003d', '', 'StopMixMonitor', '0x7f238c003590', NULL, NULL, NULL, '2026-07-26 14:18:07', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '657', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003e', '', 'StopMixMonitor', '0x7f23b8005de0', NULL, NULL, NULL, '2026-07-26 14:18:22', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003f', '', 'StopMixMonitor', '0x7f23e000cad0', NULL, NULL, NULL, '2026-07-26 14:18:42', 34, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011001100', 'robot', 'outbound-dialer', '\"\" <15011001100>', 'PJSIP/99999999-00000040', '', 'StopMixMonitor', '0x7f2368005f00', NULL, NULL, NULL, '2026-08-01 19:08:12', 101, 98, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '045234245', 'robot', 'outbound-dialer', '\"\" <045234245>', 'PJSIP/99999999-00000042', '', 'StopMixMonitor', '0x7f23d4002780', NULL, NULL, NULL, '2026-08-01 19:13:42', 29, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15645484', 'robot', 'outbound-dialer', '\"\" <15645484>', 'PJSIP/99999999-00000044', '', 'StopMixMonitor', '0x7f232800e120', NULL, NULL, NULL, '2026-08-01 19:37:32', 211, 207, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1002', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'StopMixMonitor', '0x7fbdb4031dc0', NULL, NULL, NULL, '2026-08-03 14:28:16', 125, 125, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1235', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'StopMixMonitor', '0x7fbd98001910', NULL, NULL, NULL, '2026-08-03 14:45:40', 74, 74, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1004', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7fbdd4003190', NULL, NULL, NULL, '2026-08-03 14:50:27', 41, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'StopMixMonitor', '0x7fbdc8002970', NULL, NULL, NULL, '2026-08-05 14:22:42', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'StopMixMonitor', '0x7fbd640031f0', NULL, NULL, NULL, '2026-08-05 14:33:51', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44444', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'StopMixMonitor', '0x7fbdb8003f50', NULL, NULL, NULL, '2026-08-05 14:44:45', 3, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '587589', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'StopMixMonitor', '0x7fbdc00209b0', NULL, NULL, NULL, '2026-08-07 02:13:00', 30, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7548', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'StopMixMonitor', '0x7fbe0402b010', NULL, NULL, NULL, '2026-08-07 02:22:58', 17, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7426', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'StopMixMonitor', '0x7fbe04020760', NULL, NULL, NULL, '2026-08-07 02:40:56', 103, 102, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'StopMixMonitor', '0x7fbdf000ccb0', NULL, NULL, NULL, '2026-08-07 02:53:09', 38, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8524', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'StopMixMonitor', '0x7fbd70001130', NULL, NULL, NULL, '2026-08-07 03:08:34', 82, 81, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85246', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'StopMixMonitor', '0x7fbd800027f0', NULL, NULL, NULL, '2026-08-07 03:12:59', 19, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '846', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'StopMixMonitor', '0x7fbd740172a0', NULL, NULL, NULL, '2026-08-07 03:26:02', 238, 238, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', 'PJSIP/livekit-trunk-00000001', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-12 03:39:36', 24, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', 'PJSIP/livekit-trunk-00000003', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-12 03:40:08', 12, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', 'PJSIP/livekit-trunk-00000005', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-12 07:47:29', 13, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', 'PJSIP/livekit-trunk-00000007', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-12 07:57:43', 9, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '54789', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'StopMixMonitor', '0x7f8f74003300', NULL, NULL, NULL, '2026-08-13 03:45:03', 45, 45, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7854', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'StopMixMonitor', '0x7f8f480031e0', NULL, NULL, NULL, '2026-08-13 04:02:20', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85425', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'StopMixMonitor', '0x7f8f78002a10', NULL, NULL, NULL, '2026-08-13 07:47:22', 25, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'StopMixMonitor', '0x7f8f04002ba0', NULL, NULL, NULL, '2026-08-13 08:07:53', 59, 58, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '588', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'StopMixMonitor', '0x7f8fc4003920', NULL, NULL, NULL, '2026-08-13 08:24:47', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'StopMixMonitor', '0x7f8f54002700', NULL, NULL, NULL, '2026-08-13 08:26:51', 52, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45235', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'StopMixMonitor', '0x7f8fb400d9e0', NULL, NULL, NULL, '2026-08-13 08:27:54', 28, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '774', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000f', '', 'StopMixMonitor', '0x7f8fc800fd10', NULL, NULL, NULL, '2026-08-13 08:55:45', 12, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7854', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000010', '', 'StopMixMonitor', '0x7f8f440098d0', NULL, NULL, NULL, '2026-08-13 09:02:12', 36, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79465', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000011', '', 'StopMixMonitor', '0x7f8f9803ded0', NULL, NULL, NULL, '2026-08-13 09:07:52', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '78495', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000012', '', 'StopMixMonitor', '0x7f8fa0004770', NULL, NULL, NULL, '2026-08-13 09:53:37', 25, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7584', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000013', '', 'StopMixMonitor', '0x7f8f0c0054b0', NULL, NULL, NULL, '2026-08-13 11:35:50', 67, 66, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000014', '', 'StopMixMonitor', '0x7f8f9800b590', NULL, NULL, NULL, '2026-08-13 13:50:29', 25, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000015', '', 'StopMixMonitor', '0x7f8f1c0032a0', NULL, NULL, NULL, '2026-08-13 14:01:42', 60, 59, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8556', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000016', '', 'StopMixMonitor', '0x7f8f30002330', NULL, NULL, NULL, '2026-08-13 14:10:47', 22, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000017', '', 'StopMixMonitor', '0x7f8ee0001200', NULL, NULL, NULL, '2026-08-13 14:32:00', 63, 63, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', 'PJSIP/livekit-trunk-00000001', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-16 09:31:49', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', 'PJSIP/livekit-trunk-00000003', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-16 09:32:33', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', 'PJSIP/livekit-trunk-00000005', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-16 09:34:08', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5000', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', 'PJSIP/livekit-trunk-00000001', 'Dial', 'PJSIP/livekit-trunk/sip:5000@8.130.81.163:5070,,r', NULL, NULL, NULL, '2026-08-16 10:13:48', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7556', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'StopMixMonitor', '0x7f4930004910', NULL, NULL, NULL, '2026-08-16 13:32:43', 34, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8845', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'StopMixMonitor', '0x7f4864002430', NULL, NULL, NULL, '2026-08-16 13:33:39', 101, 101, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-17 13:13:28', 13, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-17 13:28:10', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5566', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'AudioSocket', '02f2121c-c33b-4b6d-8a44-0b1e677cb537,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-17 13:33:04', 71, 71, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8667', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'AudioSocket', '9580f545-24e4-48e1-947c-532a21c7d2b9,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-17 13:34:32', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '895', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'AudioSocket', 'e5d503d8-db70-45ee-881f-ae802d236985,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-17 14:29:16', 102, 101, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '963', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'AudioSocket', 'c43de37f-4c81-451a-b24a-0a166e0cd997,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-17 14:35:20', 34, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '964877', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'AudioSocket', '99e71139-1f17-4d4d-ad5f-a3c2d7901664,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-17 15:01:10', 161, 160, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'AudioSocket', '4a1f7bd0-f6cd-427c-9c0a-8fb5e537e9d7,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-18 08:15:26', 16, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'AudioSocket', '43a332c1-08ef-4ec0-9b6c-13f0525e4862,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-18 08:15:51', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4268', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'AudioSocket', 'a16fe10d-f508-4209-a30c-19a348e2d1ac,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-18 08:29:15', 75, 75, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7748', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'AudioSocket', 'c51bc861-3442-4ca9-8f91-625ffd5781c6,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-18 09:04:28', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '74458', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000f', '', 'AudioSocket', '03d2363f-83de-4071-94b8-3e1d66ad34d7,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-18 09:06:50', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9465', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000010', '', 'AudioSocket', '8d3e95e4-839b-4bfb-a9cc-dca34c0baac6,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-18 09:17:04', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '75425', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000011', '', 'AudioSocket', '04643b2e-2400-4b87-b275-3ecbda257bad,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 02:21:37', 39, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7854', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000012', '', 'AudioSocket', 'fbf80b78-ab50-4d2a-b8c6-00c8d98dfd66,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 02:24:58', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7458', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000013', '', 'AudioSocket', '7b104b5d-82cd-4518-b499-bbe5a9bc55e1,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 02:32:20', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7946', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000014', '', 'AudioSocket', '2eca694b-100f-4367-912c-83b986dded9a,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 02:38:23', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7854', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000015', '', 'AudioSocket', '93650ab6-6c15-4c61-a6e0-aeec673aee12,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 03:02:04', 83, 82, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '74958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000016', '', 'AudioSocket', 'b2843b70-bd40-4eff-b116-0dc4e243e203,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 03:05:44', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79465', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000017', '', 'AudioSocket', 'aff66b0f-87fa-4fb3-9fcf-7395e5d0d0b5,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 03:06:42', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '745', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000018', '', 'AudioSocket', '1e8c079a-08f1-4fd4-932f-99f4661f7f91,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 07:05:29', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7489', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000019', '', 'AudioSocket', 'e2e938c4-f95a-4bdc-bc8f-cbfe186a8d98,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 07:10:13', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7854', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001a', '', 'AudioSocket', '19c3cb04-7a07-4032-8bc9-f56024ba31b4,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 07:10:59', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '744968', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001b', '', 'AudioSocket', 'fdeaf99c-fec6-4e77-a886-c1074f48706f,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 08:01:55', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7946', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001c', '', 'AudioSocket', 'f1c104ad-5f38-41d0-a48b-3d6dd0ff7e4f,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 09:47:28', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49561', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001d', '', 'AudioSocket', '1c6ab703-f286-4453-a759-ff9218b9b5b7,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 09:48:23', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4521', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001e', '', 'AudioSocket', 'a806bf03-9e5a-4c42-ab3d-2812d4d5eebf,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 09:49:54', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8246', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001f', '', 'AudioSocket', 'fac0c222-ca8c-46a2-9fc3-7f39a50db14a,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 10:05:00', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '966', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000020', '', 'AudioSocket', 'e0e0e5b0-8f11-4dc7-856b-bffa80849b2c,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 13:11:37', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7546', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000021', '', 'AudioSocket', '196862d0-77db-4ecc-ac6e-d394a16580b6,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 14:13:17', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000022', '', 'AudioSocket', '7bd8ca9b-c73e-46fb-9a15-fc377d916332,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 14:19:46', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6544', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000023', '', 'AudioSocket', '1b3118c7-9138-48cd-9ac9-a909058fc611,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 14:30:13', 12, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6321', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000024', '', 'AudioSocket', '9ef85db1-36d6-44f4-8d34-6554dd2b1f79,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 14:44:13', 12, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000025', '', 'AudioSocket', '06eaedc1-2168-4921-a28a-c16053b57501,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 15:23:46', 3, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '74955', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000026', '', 'AudioSocket', 'f2074bc6-b715-48ed-8b88-e23d3831df4a,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 15:27:32', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000027', '', 'AudioSocket', 'cae5f368-a2ce-4d0c-a94e-8aa0ff64ffda,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 15:34:58', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000028', '', 'AudioSocket', 'ee4288bc-7d8a-4b46-8c95-62ac78e6cd00,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-19 15:47:20', 16, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4495', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000029', '', 'AudioSocket', 'b0fa2a04-7d20-48c9-81f4-d75a7aa3bf87,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 03:01:12', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45872', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002a', '', 'AudioSocket', '6456ea53-d4b0-4690-b832-1213d054a614,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 03:41:17', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4528', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002b', '', 'AudioSocket', 'ac188363-7d97-47e0-9f37-18658ab73d01,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 03:43:09', 36, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '452894', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002c', '', 'AudioSocket', '89c9cefc-4b43-4a16-a0a6-2a198f9bc818,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 07:02:19', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '41265', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002d', '', 'AudioSocket', '3212d73d-40c8-4b23-9c47-724da794deed,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 07:30:48', 79, 79, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4986', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002e', '', 'AudioSocket', 'd7986d56-fb1f-4eb4-acb1-38c049248a51,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 09:13:20', 56, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002f', '', 'AudioSocket', '5d36f88a-3d11-4c6a-92e8-70a04a91117e,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 14:13:38', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '495', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000030', '', 'AudioSocket', 'af7ee614-31d9-4ae8-9d91-68f4012f9e84,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 14:15:21', 75, 75, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000031', '', 'AudioSocket', '47801700-5108-4766-9b86-1c4265db3d25,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 14:47:24', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7944', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000032', '', 'AudioSocket', '7942e37c-4966-4935-b1cd-bb9b0e808a44,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 15:01:51', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45254', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000033', '', 'AudioSocket', 'bcff2bea-8d42-433f-ba70-e25f45992e80,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 15:02:09', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '749', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000034', '', 'AudioSocket', '5999e7b2-14af-44bc-af17-b3461eefe41e,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 15:04:28', 43, 43, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000035', '', 'AudioSocket', '5bd73184-0ca5-4c6a-82d2-ff29cbe1313e,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-20 16:03:07', 38, 38, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4528', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000036', '', 'AudioSocket', 'b951d618-3fad-4162-9f07-d4244bd373ac,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 01:56:18', 24, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000037', '', 'AudioSocket', '766ed086-2e4e-47b0-bc37-b02f9e5e2958,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 01:57:03', 50, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4976', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000038', '', 'AudioSocket', '81b03d1f-999c-49e4-974b-2aea8c694318,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 01:58:31', 27, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4956', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000039', '', 'AudioSocket', '045e6be6-403e-4368-9317-58205e8d646a,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 01:59:01', 39, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4852', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003a', '', 'AudioSocket', '411b135d-a6e4-4229-90c8-fc9044acda0e,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:02:56', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4477', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003b', '', 'AudioSocket', '46bcd5a5-fda4-4275-97b7-1997c1f4b4a6,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:04:16', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7495', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', '', 'AudioSocket', '5b81ca11-008e-4760-b0ad-ec664632aedd,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:05:37', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4985', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003d', '', 'AudioSocket', 'ee25d21e-b6b6-4e5b-b7e9-31b5bbe132f0,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:07:00', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003e', '', 'AudioSocket', '2cc83de8-3b62-4054-958c-54966bd10c5b,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:08:47', 128, 128, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4589', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003f', '', 'AudioSocket', '3cf28068-653f-444b-a3aa-5985e8dd3bda,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:54:18', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49567', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000040', '', 'AudioSocket', '069e1212-3b24-4ee8-bb56-2dc6687f1291,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:54:38', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000041', '', 'AudioSocket', '5ad0c565-4aff-4db1-9caf-aed086c02d03,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:56:16', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4955', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000042', '', 'AudioSocket', '09677b62-49e0-4357-b9d9-05ef612b22de,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:56:36', 7, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000043', '', 'AudioSocket', '8ed6fbad-6f49-4a55-ae48-cfaa994a64db,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:57:33', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4458', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000044', '', 'AudioSocket', 'f2d142b4-c50d-4f6b-bceb-d672b1af72b2,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:57:51', 7, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '458', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000045', '', 'AudioSocket', '2888a83d-a04a-4355-9ada-8dda53205c78,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-21 02:58:06', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000046', '', 'AudioSocket', '3f288ebc-1b1e-452e-ac3c-a255dc7a4814,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-23 13:08:11', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7794', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000047', '', 'AudioSocket', '2c42ce69-c94b-423b-8b2d-ba8e3edb0129,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-23 13:09:19', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49867', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000048', '', 'AudioSocket', '8fc8ac35-ffa6-44da-986f-c9a92ea19f02,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-23 13:09:48', 97, 97, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '495674', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000049', '', 'AudioSocket', '0c3da3c2-6b67-4678-b035-b15b22479d07,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-23 13:12:34', 353, 353, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '447', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004e', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-24 07:05:11', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '447', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004f', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-24 07:05:25', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000050', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-24 07:10:56', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44985', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000051', '', 'AudioSocket', '94be9702-9ffc-46c1-888f-212b59703448,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 07:42:26', 44, 44, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4798', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000052', '', 'AudioSocket', 'f6063efc-a283-43e6-bc20-1f6b26d226be,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 07:58:51', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7458', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000053', '', 'AudioSocket', '703521cc-3d36-427f-8cc9-101dec4b0edb,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 08:40:02', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45679', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000054', '', 'AudioSocket', '02bce485-084a-4085-8837-9a1e436e59fe,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 08:54:36', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4857', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000055', '', 'AudioSocket', 'b7adcaf5-2017-4308-88fb-049cab989286,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:09:44', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7494', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000056', '', 'AudioSocket', 'c1925d28-c81c-4a51-88be-a3cc1abdc994,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:10:24', 24, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '785489', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000057', '', 'AudioSocket', '843a0b6e-4d78-4409-bfe5-af9c820c6dae,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:11:13', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '784', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000058', '', 'AudioSocket', '1c6a6b73-318f-4478-bd41-4c9c6c83cced,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:11:32', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '78', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000059', '', 'AudioSocket', '2eff86ff-0ef2-4125-bca1-711cb27babad,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:11:50', 11, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8547', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005a', '', 'AudioSocket', '4f63fe4d-6379-480e-9917-130c9c8974be,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:12:41', 107, 107, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005b', '', 'AudioSocket', 'efe9d7ca-0f42-45c4-b095-15b3b9210fd0,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:14:39', 20, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4495', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005c', '', 'AudioSocket', '06ad40d4-826f-461e-8f57-54aa8df83ee9,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:17:41', 89, 89, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4944949', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005d', '', 'AudioSocket', '3c27a727-71a0-4127-864e-7e58644d360b,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:19:33', 60, 60, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7854', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005e', '', 'AudioSocket', 'b3b42cfb-ef6a-406d-b6f7-e8cd3d0a4fd0,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:21:12', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '78544', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005f', '', 'AudioSocket', '2b47d190-0048-4cd1-b474-e7f34f1bd566,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:21:51', 21, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449784', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000060', '', 'AudioSocket', '6bbc6218-b7d6-44fe-bebb-84fd2aa63fde,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:23:07', 68, 68, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000061', '', 'AudioSocket', '7bd2b22e-0517-4207-b56d-3ec276af3e40,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:24:53', 91, 91, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '48844', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000062', '', 'AudioSocket', '6b1261cf-dd40-4809-b0bb-3bcc081d09e1,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 09:26:40', 44, 44, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4474', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000063', '', 'AudioSocket', '51a08677-8545-4dd8-b1ec-c6a8351f505b,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 14:16:23', 107, 107, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000064', '', 'AudioSocket', 'cfdfbd6a-1818-49ef-a9b1-373137e08417,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 15:30:08', 48, 48, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49468', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000065', '', 'AudioSocket', 'f78d9646-01e5-4efd-a144-f372b3fbb4bb,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 15:33:20', 83, 83, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000066', '', 'AudioSocket', '78b23261-2e33-4c1b-bad7-7449b2b2cf80,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 16:12:12', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '885', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000067', '', 'AudioSocket', '088dcddf-5ac9-4c2f-a40a-e3cde8022caf,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 16:15:20', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000068', '', 'AudioSocket', 'e4905a63-a1b5-4521-88e9-239590ceb895,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 16:16:25', 52, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9985', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000069', '', 'AudioSocket', 'eeb60ec6-0e94-4aa4-9dcc-e993532c9161,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 16:23:40', 38, 38, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '988', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006a', '', 'AudioSocket', '1bc4a8b8-d016-4cb9-a1a8-a709e67d2267,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-24 16:43:27', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55569', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006b', '', 'AudioSocket', '22a0c48d-d82a-4e49-a6a4-32cdbc31a3fd,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-25 05:42:21', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8856', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006c', '', 'AudioSocket', '1918eecc-9ae4-4485-b7bb-e69845b7e5c1,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-25 05:49:21', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96544', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006d', '', 'AudioSocket', '39bc1b18-cff2-49d4-a69b-cf635857e616,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-25 05:50:20', 34, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44795', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006e', '', 'AudioSocket', '3043c3d4-da98-41eb-88c6-a560487cafbe,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 08:14:22', 57, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006f', '', 'AudioSocket', 'e204fe6d-79d6-4d84-a896-01acead5e93b,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 13:55:50', 38, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449785', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000070', '', 'AudioSocket', '58b10236-5458-42d6-bac0-31d72bca7a19,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 14:27:43', 48, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5665', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000071', '', 'AudioSocket', '1238a304-10cf-4ded-ad07-a6c752512e48,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 14:29:48', 38, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000072', '', 'AudioSocket', 'c0989417-59b0-4d35-bc29-28a660398ad7,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 14:40:59', 34, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000073', '', 'AudioSocket', '926e0a98-931a-4f55-9936-ad55da39a5ec,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 14:44:19', 33, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '446', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000074', '', 'AudioSocket', '1a871110-ed21-4943-abfa-768144d21310,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 14:45:55', 52, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44976', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000075', '', 'AudioSocket', '1a468bfe-a80f-40df-91ac-12d7af7dd6ec,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 14:47:18', 29, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000076', '', 'AudioSocket', '19064a19-9f20-44be-8881-312ca2eadb88,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 15:21:07', 26, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9655', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000077', '', 'AudioSocket', '2cc10207-8d89-4435-a7ac-ea4d76f6ba46,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 15:21:39', 59, 59, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000078', '', 'AudioSocket', '99fffb18-344a-4d79-9213-6bfad5315dac,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 15:56:18', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000079', '', 'AudioSocket', '7c5684be-2816-4233-82d9-df549a86c16a,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 15:56:51', 12, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007a', '', 'AudioSocket', 'd618d829-d93b-43d6-9bda-447485c1bafd,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 16:15:22', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007b', '', 'AudioSocket', '6fe399b3-46e3-43ac-b425-8682d72cf525,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 16:15:53', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4797', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007c', '', 'AudioSocket', '56288c9d-c7d0-4efc-9604-89b52870b2d7,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 16:18:06', 22, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49476', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007d', '', 'AudioSocket', '7d65d6e9-b6f1-4570-937f-daabfb5a03ca,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-26 16:18:33', 13, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '447987', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007e', '', 'AudioSocket', '51e8c63f-c153-437a-9f8c-c6a4d70ea54e,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 09:41:41', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007f', '', 'AudioSocket', '6c0e835d-011a-4514-ba96-c34750dc5706,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 09:42:23', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4974', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000080', '', 'AudioSocket', '9415fc47-b75b-4d46-a050-553c7f262939,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 12:24:34', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000081', '', 'AudioSocket', 'e14f2452-c27a-4937-b873-134fde8ca396,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 12:24:46', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7997', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000082', '', 'AudioSocket', '4cb4f2d9-9897-4185-b825-344e83b7ad81,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 12:56:51', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4444', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000083', '', 'AudioSocket', '233f1b0e-15bd-4584-b367-4db9646b7700,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 12:57:04', 11, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '77948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000084', '', 'AudioSocket', 'a48e5642-d1a2-4d4f-92b1-4c915ed7c511,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:03:36', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9994', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000085', '', 'AudioSocket', 'f47e8b60-7d47-45e8-9ec3-408ee4382292,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:03:53', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449797', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000086', '', 'AudioSocket', 'd18cb081-c9f2-4a85-bac6-5c5564e80128,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:04:10', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6548', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000087', '', 'AudioSocket', '7d0a07e3-e03d-41e4-b3b0-3215b36bef8a,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:17:45', 18, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6524589', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000088', '', 'AudioSocket', 'c928ca51-7a4e-4f21-a5bf-b4d0440fbe04,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:18:12', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45665', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000089', '', 'AudioSocket', '1ed55f54-dd37-43b9-9910-648676b236cd,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:19:05', 38, 38, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6324458', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008a', '', 'AudioSocket', '8da2936f-67c5-4db6-97f6-bd20a870ff39,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:19:52', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6523', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008b', '', 'AudioSocket', '97c14aa7-e590-4b3e-be59-797797b7ca03,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:35:27', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '654258', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008c', '', 'AudioSocket', '95445996-e4c4-4fbb-9258-98e8358f1ed0,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:35:43', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '47978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008d', '', 'AudioSocket', '57379d75-6781-4530-b5c5-17d3d471abca,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:51:39', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '47669', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008e', '', 'AudioSocket', 'da4f2143-fb99-4210-b8df-b003245a2420,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 13:51:56', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9494478', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008f', '', 'AudioSocket', '5454556c-4d7d-46e7-8ee9-be17eb50a2a8,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 14:13:23', 48, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4494', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000090', '', 'AudioSocket', 'f2e8df30-0ac6-4181-88c5-2af01c39fee3,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 14:23:17', 142, 142, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44997', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000091', '', 'AudioSocket', '539e8300-c7d9-4a74-8148-d352774a0ce8,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 14:36:46', 67, 67, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000092', '', 'AudioSocket', 'fb3e37d8-8a6b-4fac-b911-eb923ac9f0ca,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 14:40:31', 23, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4498', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000093', '', 'AudioSocket', '30f95afc-ba66-4efd-a851-5bf6bad4edb5,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 15:05:35', 24, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000094', '', 'AudioSocket', '3a9a2657-b280-41e0-8890-5e3ba2eecdca,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 15:16:09', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000095', '', 'AudioSocket', '7722dd8e-cac5-410b-b3c4-edfadd9f84a9,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 15:17:02', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '47978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000096', '', 'AudioSocket', '8aa46b19-fe21-462e-9ce0-a738a93aaa4c,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 15:19:39', 7, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AudioSocket', '6703c3fc-4c37-46b4-8070-864610a0d02c,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:01:35', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4497', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'AudioSocket', 'e7916ed7-2a4c-4209-814a-b34e1920b4f6,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:02:25', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79485', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AudioSocket', '86bff85c-d929-48c5-b572-d33712a0edc9,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:05:55', 13, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49784', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'AudioSocket', '83343fa6-4529-44fb-b9ad-7e65ee7b60cb,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:06:13', 34, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'AudioSocket', '6b994239-3803-43d5-92c5-384b7bc679a0,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:13:24', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'AudioSocket', '51833f7f-4b37-4186-aa43-6ac5a356de06,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:25:20', 25, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49785', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'AudioSocket', '9bcf6def-3342-4b03-989c-6658fa52cdd4,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:27:09', 34, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4848', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'AudioSocket', '43efcaf6-155d-4610-a181-bc477fbb5d4b,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:31:23', 25, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4787', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'AudioSocket', 'a85eabaf-b364-4600-a45d-35d7d154c33c,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-27 16:43:28', 24, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44798', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'AudioSocket', 'f9809a62-41b7-43af-8e47-71b5700ccaa8,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 03:59:54', 25, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4798', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'StopMixMonitor', '0x7f3b080026d0', NULL, NULL, NULL, '2026-08-28 04:01:34', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44985', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'AudioSocket', '55f2af75-fdba-40b3-b54b-03bef368f2e9,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 07:01:42', 19, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4479', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'AudioSocket', '6b49ac4f-9e1a-4f8d-bf61-22384d5a6c84,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 07:12:00', 20, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4798', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'AudioSocket', '3283282a-58c4-4843-be10-0755abc9205f,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 08:16:19', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'AudioSocket', '34d664b2-e399-49ff-bea6-44e97b2ffac9,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 08:17:24', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '949', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'AudioSocket', 'ce4db126-4b1a-4035-80d3-c65b627fb4c5,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 09:45:48', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-28 13:10:58', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '966', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000f', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-28 13:11:17', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '456', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000010', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-28 13:11:37', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000011', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-28 13:13:12', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '665', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000012', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-28 13:14:43', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000013', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-28 13:16:40', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000014', '', 'Hangup', '', NULL, NULL, NULL, '2026-08-28 13:18:18', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '65', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000015', '', 'AudioSocket', 'fd45a509-5a47-4c97-ba1b-d90ba226b1b7,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 13:48:27', 77, 77, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '65', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000016', '', 'AudioSocket', 'aa1eb85b-eaeb-4acb-a3ea-35383bfcd5a0,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 13:51:00', 48, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '955', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000017', 'PJSIP/1001-00000018', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-08-28 13:52:28', 55, 55, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9486', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000019', '', 'AudioSocket', '243382e2-0617-420b-8962-058b7e8652dc,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 14:07:14', 63, 63, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '95', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001a', '', 'AudioSocket', '1a13e35a-c11e-42cb-b6ed-7adc407f914e,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 14:08:34', 7, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '95', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001b', '', 'AudioSocket', 'd9ab1219-9ce6-480a-8bda-e2d1aed1174c,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 14:08:47', 49, 49, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '848', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001c', '', 'AudioSocket', 'af4cbcde-c61d-493c-b03e-245cdc3ac7bb,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 14:10:21', 29, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15515515442', 'robot', 'outbound-dialer', '\"\" <15515515442>', 'PJSIP/99999999-0000001d', '', 'AudioSocket', '41d728ff-163c-44cc-a956-98ac95729740,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 16:07:37', 142, 137, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44979', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001e', '', 'AGI', 'agi://localhost:4573/call.agi?type=1', NULL, NULL, NULL, '2026-08-28 16:23:35', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79984', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001f', '', 'AudioSocket', '5cbefa83-2d17-4149-a1d1-ab407fe0c61d,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 16:24:48', 18, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '794', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000020', '', 'AudioSocket', '3711f5b0-0a8c-4b31-aefc-5df392829ff2,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 16:42:48', 13, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15515515441', 'robot', 'outbound-dialer', '\"\" <15515515441>', 'PJSIP/99999999-00000021', '', 'AudioSocket', 'eb6d1d78-c955-418b-827f-7c642c789464,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 16:50:29', 12, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4994', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000022', '', 'AudioSocket', '33267468-59cb-48b7-a695-1e4975b308ec,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 17:13:05', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15515515445', 'robot', 'outbound-dialer', '\"\" <15515515445>', 'PJSIP/99999999-00000023', '', 'AudioSocket', 'ffa1492e-26dd-45d0-81ee-4c3fa49d6a54,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 17:13:53', 14, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4979', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000025', '', 'AudioSocket', 'c189be84-0160-4b88-8717-d912b5d2b62c,127.0.0.1:8091', NULL, NULL, NULL, '2026-08-28 19:04:31', 19, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449884', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000026', '', 'AudioSocket', 'a11f20f4-e576-40e2-a7a2-09fe29b5adfd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 09:20:16', 53, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000027', '', 'AudioSocket', 'f840e296-ff3a-4a18-a4ec-b16ccc569094,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 09:44:04', 14, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49478', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000028', '', 'AudioSocket', '24cc90a9-d50d-416e-8e3b-4005f0857a81,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 09:44:32', 49, 49, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '3255', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000029', '', 'AudioSocket', '6b396e4b-5c89-443d-8e57-cfb0511f6159,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 09:45:52', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '111', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002a', '', 'AudioSocket', '98169234-30a9-49b0-9fe5-1c18a2f62888,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 09:53:53', 78, 78, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002b', '', 'AudioSocket', '30b32e13-d1dc-4e5d-885e-3b2dddc7ef84,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 09:58:35', 13, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '111', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002c', '', 'AudioSocket', 'f9a75e98-9e08-4223-95db-a7e8622f5745,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 09:59:00', 229, 229, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79997', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002d', '', 'AudioSocket', '21c1ea4b-82f5-447d-8eef-e5ab37527168,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-01 10:04:28', 15, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002e', '', 'AudioSocket', 'a70a1106-fa08-467c-86bf-aba2aa30e760,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-03 01:00:25', 15, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4994887', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002f', '', 'AudioSocket', 'c995ec6a-2424-418f-b065-49c9857bc1d6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-03 01:03:48', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '111', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000030', '', 'AudioSocket', '5594bec2-6500-408f-a277-08d44417e477,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-03 01:07:23', 48, 48, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '11', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000031', '', 'AudioSocket', 'df586ba0-a4c9-4bac-b604-c1943675256c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-03 02:37:04', 11, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4499', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000032', '', 'AudioSocket', '055eea00-da90-42b3-8a68-b0d0c3864530,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 01:27:15', 4, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '11', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000033', '', 'AudioSocket', 'afcdcfc3-3a3c-4378-a068-1b2727857724,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 01:39:36', 5, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '11', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000034', '', 'AudioSocket', '0d567b2e-2345-4395-aa6a-f508ce1c36dd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 02:05:43', 9, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '11', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000035', '', 'AudioSocket', 'a16a3bff-81d2-44ad-a24b-f9f6c021a5cc,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 02:11:00', 98, 98, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49778', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000036', '', 'AudioSocket', '55673b55-61f6-4cb6-8b7c-c6b462f729b5,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 17:42:57', 82, 82, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000037', '', 'AudioSocket', '7705856a-5634-49c2-8419-5deb73281220,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 17:46:48', 149, 149, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79748', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000038', '', 'AudioSocket', 'b5b96eef-263b-4281-8e34-d3c8344d07a2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 18:31:56', 134, 134, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000039', '', 'AudioSocket', '96ce0bb0-c43b-40e3-bf40-d2b6a700e183,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-04 18:34:52', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '54628', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003a', 'PJSIP/1001-0000003b', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 07:21:25', 62, 62, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', 'PJSIP/1001-0000003d', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 08:34:29', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', 'PJSIP/1001-0000003e', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 08:35:32', 6, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', 'PJSIP/1001-0000003f', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 08:36:09', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '564', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000040', 'PJSIP/1001-00000041', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 10:28:08', 65, 65, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '564', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000040', 'PJSIP/1001-00000042', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 10:29:28', 8, 8, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '564', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000040', 'PJSIP/1001-00000043', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 10:29:42', 3, 3, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '456', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000044', 'PJSIP/1001-00000045', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 10:36:05', 13, 13, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '456', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000044', 'PJSIP/1001-00000046', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 10:36:24', 4, 4, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '655', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000047', '', 'AudioSocket', '1b2cbf7b-b221-43a0-b7d5-cd7207ff211c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-05 10:42:46', 42, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '87269', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000048', '', 'AudioSocket', '55f5ed11-e71f-441b-8bad-777e005aef5f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-05 10:44:18', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '87265', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000049', '', 'AudioSocket', '22577c05-000b-490d-a7de-9df5338455c1,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-05 10:46:06', 44, 44, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66523', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004a', 'PJSIP/1001-0000004b', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:10:04', 22, 22, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66523', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004a', 'PJSIP/1001-0000004c', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:10:31', 3, 3, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66523', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004a', 'PJSIP/1001-0000004d', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:10:49', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004e', 'PJSIP/1001-0000004f', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:29:28', 14, 14, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004e', 'PJSIP/1001-00000050', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:29:47', 3, 3, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96254', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000051', 'PJSIP/1001-00000052', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:44:15', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96254', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000051', 'PJSIP/1001-00000053', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:45:09', 2, 2, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96254', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000051', 'PJSIP/1001-00000054', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:45:17', 2, 2, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96254', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000051', 'PJSIP/1001-00000055', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:45:36', 5, 5, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96254', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000051', 'PJSIP/1001-00000056', 'Queue', 'supporttest01,cn,,,20', NULL, NULL, NULL, '2026-09-05 11:45:46', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4498', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000057', '', 'AudioSocket', 'e0b8ca43-2c7c-4c0b-823b-f40ebdbc5ea5,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-06 08:29:30', 53, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4499', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000058', '', 'AudioSocket', '4dd74e4f-b552-4a8a-8fb4-c31e4edaabd5,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-06 08:30:40', 64, 64, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49784', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000059', '', 'AudioSocket', '87db7367-737f-4993-9f1d-4ea970257640,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-07 16:35:11', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44479', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005a', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-08 07:12:53', 3, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005b', '', 'AudioSocket', 'a7a267c0-6905-44e1-becf-8d91a3b8c058,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 07:41:52', 32, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4464859', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005c', '', 'AudioSocket', '4f7c3f3e-1d87-424a-b3a4-388aa0ed473c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 07:42:44', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4948874', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005d', '', 'AudioSocket', '01faa842-f4f2-4193-8b26-d6f7530e9aa9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 07:43:29', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44994', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005e', '', 'AudioSocket', '1849a2ae-dea6-4e6b-8699-065c667e0052,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 07:46:11', 38, 38, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94498', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005f', '', 'AudioSocket', 'e5b7fa35-32e1-4ba6-9cbd-973db01d3264,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 07:49:43', 6, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000060', '', 'AudioSocket', 'a4ffee33-8b41-44ce-92e9-e31a0aee3432,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 07:50:49', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4944887', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000061', '', 'AudioSocket', '9c8d31ec-a9fb-407c-9427-9ddda88ff1e9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 07:51:18', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '47948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000062', '', 'AudioSocket', '25fff6af-eb69-4ada-8111-d4cf2332e60c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 09:39:39', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000063', '', 'AudioSocket', 'f4eeab1b-e8bd-463c-bb3c-e574f7c7d8ff,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 10:02:51', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000064', '', 'AudioSocket', 'd9923858-3d9d-4258-a415-620ab1e02418,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 10:15:52', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4946', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000065', '', 'AudioSocket', '490a6b03-78d2-4154-a00c-2692100aa574,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 10:24:19', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000066', '', 'AudioSocket', 'a23d71f5-2813-4eda-8303-5632677c4f8c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 13:47:54', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7848', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000067', '', 'AudioSocket', '42d49355-a8f6-4b65-924e-4be4075c9ee7,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 13:56:09', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66666', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000068', '', 'AudioSocket', '95aa6add-c233-43fb-be06-fa2cff982e6a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 13:56:49', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '794658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000069', '', 'AudioSocket', '9b63b3fe-7ecb-4e99-84a3-600ca3ad20bd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 13:58:28', 40, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '665258', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006a', '', 'AudioSocket', '79cae1ce-4cd5-47ae-932b-dfe806faffbc,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 14:14:35', 102, 102, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006b', '', 'AudioSocket', '974ef52e-a486-4b75-a59d-fb2464bae993,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 14:16:49', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45326', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006c', '', 'AudioSocket', '40efd5a0-8ade-43e6-b43d-dafdfaf78a1c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 14:17:58', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '794658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006d', '', 'AudioSocket', 'd1c7f18f-6b9d-4ff2-8f90-89bcc7f2a63c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 14:38:45', 83, 83, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8524637', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006e', '', 'AudioSocket', 'fef8ae3b-98c1-4bfa-bff5-f2ab6c61f699,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 14:41:04', 50, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '794658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006f', '', 'AudioSocket', '55ce2b17-db69-4921-8892-947f164ae1bd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 14:43:57', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855426', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000070', '', 'AudioSocket', '6331475e-8997-4c72-ad5b-1ba3f33cceb2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 14:45:10', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000071', '', 'AudioSocket', '37b0ed0c-8686-4cae-8be4-6d6724fc0802,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:11:17', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7946', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000072', '', 'AudioSocket', 'd64a3374-937c-42dc-9129-b80c7e473a0b,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:25:01', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449498', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000073', '', 'AudioSocket', '50fb5c33-37b7-4830-8263-3ab826216c25,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:25:52', 38, 38, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4659', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000074', '', 'AudioSocket', '187425b0-a8eb-4541-8ac9-f428b74c98d3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:26:48', 29, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '63457', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000075', '', 'AudioSocket', 'adda8185-1d1f-4da9-a56c-ad55a75396c4,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:27:52', 39, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7946', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000076', '', 'AudioSocket', '20428059-b7fa-492b-8ee9-656caef706db,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:53:53', 46, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '698234', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000077', '', 'AudioSocket', '5529bee2-22f9-4a95-adc6-51c83b9e3b84,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:55:33', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4916', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000078', '', 'AudioSocket', 'b1f7b9d0-78a4-474d-8b9b-cf63673438b4,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:56:57', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000079', '', 'AudioSocket', '05d5011a-526d-409d-a25e-bd45ca948a63,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-08 15:57:59', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007a', '', 'AudioSocket', '4aed4673-a6c3-46d5-b92d-611a0e562bc0,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-09 09:42:01', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6497', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007b', '', 'AudioSocket', '75283350-dbbb-4544-a303-dfae8c08b6d6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-09 09:59:06', 101, 101, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79468', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007c', '', 'AudioSocket', 'd8be688c-8376-4679-9816-64ab16333f90,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-09 10:11:20', 97, 97, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9467', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007d', '', 'AudioSocket', '6230b141-28aa-47ee-8dbe-3fb4b2e51de9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-09 10:31:29', 85, 85, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49768', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007e', '', 'AudioSocket', '06ade0da-9e28-4ec1-863b-37f8994a3fae,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 01:13:29', 73, 73, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '11', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000007f', '', 'AudioSocket', 'f8abe225-74b9-4a77-91e7-67c6f6e1d5aa,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 01:15:56', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000080', '', 'AudioSocket', 'f17ba484-a38f-4e69-b14c-58b5268a3ab6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:02:49', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7468', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000081', '', 'AudioSocket', '530932ba-5ee1-4669-b089-9f3e86f980bd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:04:45', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4786', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000082', '', 'AudioSocket', 'cfb017e6-daba-4188-8c15-5323bc73c7f8,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:06:36', 68, 68, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '494675', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000083', '', 'AudioSocket', 'd0e142b3-095d-4507-9b64-f4098ce5d6a9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:18:26', 37, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4675', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000084', '', 'AudioSocket', 'cfbfafcc-86f7-4f1d-b737-fe1a2afa9bd9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:22:23', 22, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000085', '', 'AudioSocket', '771dbe8b-11a9-4b3c-8384-d382b1c81edb,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:31:37', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000086', '', 'AudioSocket', '175a6681-8f37-4c4f-bb17-868fbc11b44b,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:34:02', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '46644', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000087', '', 'AudioSocket', 'a71c2585-7f11-43c4-aa58-93068e4cc79a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:34:13', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4464', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000088', '', 'AudioSocket', 'd3d60bcb-a71c-4dcd-9e77-a635381321fe,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:34:27', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4799', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000089', '', 'AudioSocket', '3966f046-217e-4e10-915b-65e3122bb8ad,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:35:19', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '467859', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008a', '', 'AudioSocket', '3adc6a4e-7c37-4bd0-a40d-19fe78f326d3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:36:53', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66448', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008b', '', 'AudioSocket', '57ecbe03-b27a-408a-bb78-0dcce7e033ec,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:37:51', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4649', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008c', '', 'AudioSocket', 'a2cd9b7c-97e5-498b-8128-c99d07b06a29,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:51:29', 40, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9467958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008d', '', 'AudioSocket', '0bb683a0-50d9-48ab-8ff7-2a2fb090def9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 03:52:39', 55, 55, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49768', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008e', '', 'AudioSocket', 'd276504e-396a-438f-8088-5a9f949c7ef6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 07:13:24', 55, 55, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008f', '', 'AudioSocket', '73a869d6-892d-4004-9339-6454cdfa0a19,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 07:18:56', 37, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '497658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000090', '', 'AudioSocket', '97e8cf49-cc9a-4d82-9ace-34689d569492,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:04:56', 42, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000091', '', 'AudioSocket', 'c31f44bb-63b6-4059-83f1-063ab645e099,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:09:50', 50, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '46798', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000092', '', 'AudioSocket', '9183c8a0-d084-4162-a35a-722988826d9d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:14:23', 57, 57, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000093', '', 'AudioSocket', '79bb44eb-9216-4226-af08-3f1d007eee88,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:18:33', 90, 89, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79646', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000094', '', 'AudioSocket', '86760c5c-a5bf-496b-9c6d-82672d40dbb4,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:21:39', 83, 83, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '463758', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000095', '', 'AudioSocket', '9de14a42-3d49-433b-971b-4e3506d5c7a2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:26:37', 70, 70, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '463758', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000096', '', 'AudioSocket', 'ab59e268-e213-4f8f-a646-1332792fa02e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:33:41', 60, 60, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '799448', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000097', '', 'AudioSocket', '7ca2d69b-6eac-4b04-8212-742189d7c672,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 08:43:02', 50, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79465', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000098', '', 'AudioSocket', 'b56ac9ea-aa5d-46ce-93b6-c7a30439cf7c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 09:15:02', 75, 75, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '794658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000099', '', 'AudioSocket', '22323970-f79b-433a-bd14-3d95ef818319,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 09:26:02', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4494978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009a', '', 'AudioSocket', '7978505b-99fb-43a1-b20e-fc3c2cdcc714,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 10:06:56', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44998', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009b', '', 'AudioSocket', 'a28b9d8c-1513-4a03-afa2-bb40a873dee4,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 10:08:09', 41, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '446784', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009c', '', 'AudioSocket', '1ebe935c-a4ed-4822-abf5-4d63367f78bc,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 10:10:07', 53, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '96487', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009d', '', 'AudioSocket', '30dc8f16-5fe9-44ff-9a99-8f87d065f2bd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 10:11:14', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '944884', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009e', '', 'AudioSocket', 'bf758fcc-70e5-4ced-9724-46f29142e6f0,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 10:12:22', 38, 38, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45789', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009f', '', 'AudioSocket', 'e95d84e2-833d-48fc-a6f6-a3fb00fc8863,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 10:13:57', 84, 84, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79468', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a0', '', 'AudioSocket', 'c02008c9-2275-4d4f-a5a1-df74095bd333,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 10:15:59', 32, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15111221155', 'robot', 'outbound-dialer', '\"\" <15111221155>', 'PJSIP/99999999-000000a1', '', 'AudioSocket', '02d5d473-c556-4d50-beb0-2c8f5f96961a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 12:32:03', 35, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '4525876', '4525876', 'outbound-dialer', '\"test\" <4525876>', 'PJSIP/1001-000000a2', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-10 12:34:27', 2, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '535', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a3', '', 'AudioSocket', 'b2d08cfc-df63-4f0e-8c44-da959853d79c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 12:35:52', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8858', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a4', 'PJSIP/1001-000000a5', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-09-10 12:36:38', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8858', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a4', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-10 12:36:49', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a6', '', 'StopMixMonitor', '0x7f3af0003500', NULL, NULL, NULL, '2026-09-10 13:12:58', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9467', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a7', '', 'AudioSocket', 'f0f7a3d2-c81d-4035-a540-d8e5ed699185,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 13:13:44', 39, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49465', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a8', '', 'AudioSocket', '601acf35-610b-4bc2-b1dd-a685c0d5180d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 13:15:50', 111, 111, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4466798', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a9', '', 'AudioSocket', '711af9e3-be96-42e2-97af-7a03428a297e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 13:17:49', 50, 50, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '794658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000aa', '', 'AudioSocket', '6dd893b7-1671-4456-af62-28956dfc8957,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 13:43:59', 41, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '794658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ab', '', 'AudioSocket', 'e42080ca-9620-4145-8181-b2b209e626a2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 15:33:34', 87, 87, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85544', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ac', '', 'AudioSocket', 'a8414e66-58d9-46ab-bfa7-38260314beaa,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 15:38:15', 80, 80, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '852369', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ad', '', 'AudioSocket', '0782891f-9971-4588-88c1-758ef50b51d6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 15:39:50', 77, 77, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '98523', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ae', '', 'AudioSocket', '0ff57438-6efa-47ae-8134-e04fc29ab8c9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 15:49:36', 52, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4237956', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000af', '', 'AudioSocket', 'a20c7988-796f-4fcd-98ed-99346f828ea4,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 15:51:04', 53, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '985436', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b0', '', 'AudioSocket', '3f9f4e7e-ef77-4436-b15a-fae1c0a2b505,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 15:54:07', 60, 60, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '431649785', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b1', '', 'AudioSocket', '9b4b7fd2-892f-4dd3-af44-7abaa542115e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 15:56:33', 61, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b2', '', 'AudioSocket', '5a91e1b8-8b5b-4e32-a192-7431746b296b,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-10 16:06:15', 52, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b3', '', 'AudioSocket', 'fb854560-fb3f-4e96-ae0c-ecad2161f9c9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:19:00', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4648', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b4', '', 'AudioSocket', '497b68ae-9dbf-4a9f-b7ae-731fecde7c22,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:20:20', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '46798', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b5', '', 'AudioSocket', '7c16b569-ca41-4426-993b-681483db50b6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:22:43', 6, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4946758', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b6', '', 'AudioSocket', 'c862f6bd-d4fd-412d-86aa-4d8cc38c036c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:22:56', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4575278', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b7', '', 'AudioSocket', 'c253783a-3673-4422-93f0-ffc8568be803,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:24:24', 51, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4479765', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b8', '', 'AudioSocket', '0590528d-7359-46f0-927f-17cae0a065f2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:26:59', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '752243648', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b9', '', 'AudioSocket', 'a518c905-16d9-4150-aed9-832099ca1e68,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:27:29', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '735468', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ba', '', 'AudioSocket', '47849225-8bb3-4990-a7f8-8bc2e2362d50,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 03:28:02', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '497658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000bb', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-11 08:18:18', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44976', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000bc', '', 'AGI', 'agi://localhost:4573/call.agi?type=1', NULL, NULL, NULL, '2026-09-11 08:25:04', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '36452', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000bd', '', 'AGI', 'agi://localhost:4573/call.agi?type=1', NULL, NULL, NULL, '2026-09-11 08:25:47', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49765', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000be', '', 'AGI', 'agi://localhost:4573/call.agi?type=1', NULL, NULL, NULL, '2026-09-11 08:27:12', 3, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1111', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000bf', '', 'AGI', 'agi://localhost:4573/call.agi?type=1', NULL, NULL, NULL, '2026-09-11 08:30:03', 3, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c0', '', 'AudioSocket', 'd9118eea-85ed-40a4-90c2-c5b3a05a7af2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 09:01:56', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79468', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c1', '', 'AudioSocket', 'f1007eff-8272-4dfc-b95a-f4f24fee7314,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 09:02:49', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '77634', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c2', '', 'AudioSocket', 'e6370c13-9e67-45e1-a870-3a7a626021a9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 09:03:35', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '494678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c3', '', 'AudioSocket', '5e48af70-86bf-4797-9919-0cf3cc91ae66,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 09:04:38', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4333345', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c4', '', 'AudioSocket', 'fc15f247-f247-43b6-9351-a0533cc2ef7d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 09:05:00', 51, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c5', '', 'AudioSocket', '754946f9-bd94-4385-a08c-43f595481742,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 09:06:41', 42, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '76645', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c6', '', 'AudioSocket', '8bd06a50-1855-457e-b56c-12bc12502c14,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 10:19:58', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4498', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000c7', '', 'AudioSocket', 'cb8434d9-e9ef-4108-a4bf-7c2216c3dd05,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 10:21:41', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '999', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ca', '', 'AudioSocket', '011060bb-f829-4b9e-98b9-6bc78f2483aa,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-11 12:06:01', 1, 1, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '497658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000cb', '', 'AudioSocket', 'aef7202d-a72f-4d9f-a491-695773e4475d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:12:26', 61, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85546', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000cc', '', 'AudioSocket', 'd6eab8dc-d61d-4f80-aa5a-7a37ded7d16f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:13:34', 85, 85, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '985', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000cd', '', 'AudioSocket', 'd77bac4a-104d-4ceb-83e2-0a98a48f0bd0,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:16:54', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '963214', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ce', '', 'AudioSocket', '5d2f5d7e-ec7a-4a2d-818c-a41189ba3272,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:17:25', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85214', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000cf', '', 'AudioSocket', 'bc34a591-39ec-464a-a5f7-2ea7a95dd63c,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:18:48', 71, 71, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '852469', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d0', '', 'AudioSocket', '87e773bb-3274-4e7a-9b57-6573564a2e5d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:20:29', 78, 78, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '996555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d1', '', 'AudioSocket', '8f45fa4b-2a07-4628-954b-809244e739ae,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:22:08', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9952', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d2', '', 'AudioSocket', '98ad9d7c-33e1-40df-991e-1dcbd698d2c3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:22:25', 39, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4976', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d3', '', 'AudioSocket', '90e9672b-d70c-450e-a1f9-84ae432f784f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:54:13', 40, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '144', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d4', '', 'AudioSocket', 'b1e13d0d-2c0b-4993-8224-d3790fd60cc3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:55:08', 40, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d5', '', 'AudioSocket', '803f29ff-dcdf-4626-b0c3-df15d971abf2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:56:36', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66655', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d6', '', 'AudioSocket', '1d776309-b214-4d4f-8b6f-6d3226bb08c3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:57:27', 48, 48, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000d7', '', 'AudioSocket', '316bd882-4c2f-4011-8629-19af2dde3641,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-12 18:59:04', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '946758', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AudioSocket', '601b5af5-43fe-4338-b301-d599b74e2bd3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-13 16:32:54', 303, 303, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44769', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'AudioSocket', 'dc999aab-11f5-4943-be1e-56321e9384ec,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-13 17:20:09', 116, 116, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44498', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'AudioSocket', '99fac38f-5772-4368-baa1-1e45f1c93eb8,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-16 09:05:39', 2, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-00000004', '', 'AudioSocket', 'd89b1352-f277-4896-8b86-fc56293a20cf,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 03:29:37', 17, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4643345', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'AudioSocket', '75c5b082-ff35-4e45-b5bd-cc8d54727714,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 03:33:01', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'AudioSocket', 'da2fe3a9-f257-4388-8150-ee792c6ca48a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 03:34:13', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-00000007', '', 'AudioSocket', '4320edd6-2100-438c-bc2b-65d077302130,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 03:41:07', 15, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9944887', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'AudioSocket', '9185d99c-9791-438b-84de-3aecdea08af0,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 03:42:29', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7444', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'AudioSocket', 'ecb278e4-0328-47c1-8e8e-ca8aa5093147,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 04:04:51', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-0000000b', '', 'AudioSocket', 'f9a45960-859b-433a-995b-f164ce5ab3a7,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 04:07:20', 53, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-0000000c', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-17 14:46:36', 12, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-0000000e', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-17 15:04:50', 10, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-0000000f', '', 'AudioSocket', 'd890388c-8b48-4f32-a2ff-a6a236e3d9ba,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 15:25:05', 47, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-00000010', '', 'AudioSocket', '65250d32-2b2a-4c4b-8bd1-d5b03662f7af,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 15:38:15', 33, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/12200000416-00000011', '', 'AudioSocket', 'df085d54-a1b7-4e02-a035-2f618edea8f6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-17 16:00:16', 28, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000016', '', 'AudioSocket', '8c505517-e4db-410e-b5fa-e99816770b9a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 09:56:33', 17, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000017', '', 'AudioSocket', 'c311a0ac-5ead-41e0-9ef2-bcf826da6d45,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 10:10:41', 15, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000018', '', 'AudioSocket', '70037e8f-054f-4cf2-86b5-90cee2ca6578,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 10:23:10', 18, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-00000019', '', 'AudioSocket', '130eeef5-cfb7-446b-9158-af44b467f0e6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 10:26:20', 10, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001a', '', 'AudioSocket', 'd4c74d44-e782-4bb4-8fc5-f5647e16c696,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 10:44:33', 34, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001b', '', 'AudioSocket', 'e0d8076e-9759-4cc9-bf7c-62672664e185,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 11:43:51', 63, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001c', '', 'AudioSocket', '3cce34e9-7783-43dd-bb6f-0287a2dd0ff1,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 11:49:11', 42, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001d', '', 'AudioSocket', '1b595752-f76e-4227-8318-68d616d59a3e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 11:50:21', 16, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011071226', 'robot', 'outbound-dialer', '\"\" <15011071226>', 'PJSIP/99999999-0000001e', '', 'AudioSocket', 'e3544999-c54c-4c33-9ec8-ea0af3c29a3f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-19 11:54:11', 26, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4497678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AudioSocket', 'a4a98d2e-aa0e-44f2-8ab4-acf483e4327b,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-20 10:03:52', 47, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79467', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'AudioSocket', '69d420fb-4bbf-4672-a5bc-2ecb29afdc76,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-20 10:05:36', 33, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449676', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AudioSocket', 'fa352fb8-1faa-4397-b7a5-3da9ca8b3b32,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-20 10:08:43', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449949494', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AudioSocket', '9ce79176-1198-4052-b903-cd49929a2ffd,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-20 10:16:05', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '789654', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001f', '', 'AudioSocket', 'e6b3d36a-4e3e-4f79-8ab6-80e165b40605,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 00:40:06', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000020', '', 'AudioSocket', 'c591a206-20b1-41db-9cc1-fa7dfac83188,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 00:42:47', 42, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000021', '', 'AudioSocket', '418112fc-d28b-4930-adbf-76ea30118f5e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 00:44:01', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000022', '', 'AudioSocket', 'c256dfeb-4a93-4659-a244-819b5b0b31dd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 00:53:29', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000023', '', 'AudioSocket', '7d891689-a0e6-461c-a8f1-9442b4cc5217,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 00:53:38', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44497', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'AudioSocket', '03860fba-1356-4c1a-b321-3abb6a52e672,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 02:05:13', 12, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000024', '', 'AudioSocket', '45163409-f4ec-41b8-a81e-426bbe71184e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 02:46:32', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444758', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'AudioSocket', '7ff9e087-5c40-454b-a934-c92af893084c,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 02:48:21', 61, 58, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000025', '', 'AudioSocket', '7d91153a-de4e-485c-8b45-52bcc42a7572,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 02:54:41', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000026', '', 'AudioSocket', '319b6bd0-f545-4cdf-b95b-707ad9f7152f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 02:55:03', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000027', '', 'AudioSocket', 'eae7cc2e-da8a-46b3-985a-b07f044d597e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 02:55:18', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000028', '', 'AudioSocket', '7d1106b7-c197-48f5-b56c-f2b88216c6a0,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:04:58', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '222', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000029', '', 'AudioSocket', '3bc2508b-d009-412b-95c3-ece7413c86aa,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:05:12', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002a', '', 'AudioSocket', '1a7d2a9e-2bad-4be7-9743-37bc8d470476,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:05:33', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002b', '', 'AudioSocket', '6a1f0e94-e84b-4eba-9776-0eefb377710a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:06:03', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '7777', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002c', '', 'AudioSocket', '3eacd02d-d14b-42f0-88e8-65960bd0617f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:06:37', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002d', '', 'AudioSocket', '4f70699d-6e56-44e3-a079-8131d0d66517,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:07:30', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '7777', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000002e', '', 'AudioSocket', '89eecafd-c6c0-45e3-a227-467a8b18256e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:08:13', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '77448', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002f', '', 'AudioSocket', '069cca15-7786-484b-946a-6a276a339b05,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:08:24', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000030', '', 'AudioSocket', '7e76b7f8-863e-4771-b31d-f9c92588144f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:08:48', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7645', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000031', '', 'AudioSocket', 'c456434d-17a2-4661-82a3-6b015541309e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:09:56', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '6464', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000032', '', 'AudioSocket', 'ea544c39-82e3-42cf-be35-2214073bed9e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:11:06', 4, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '88888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000033', '', 'AudioSocket', '9d6bedc7-6a17-455e-8f5f-ba5472ef0c35,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:14:39', 3, 3, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8888', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000034', '', 'AudioSocket', '5c0e4490-38b4-415c-9d4f-1f33aa243ef2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:14:45', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '111', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000035', '', 'AudioSocket', '50a61949-3c1b-4c8c-b723-bd0e22b6a778,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 03:19:57', 7, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444994', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'AudioSocket', 'a82dd906-6af8-4cd9-bef0-eb772b1b359f,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 03:37:53', 49, 49, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444994', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'AudioSocket', 'af5f8dc8-f8f0-491e-952b-fe689c660c65,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 03:43:14', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4499488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'AudioSocket', '56eb20ec-d2d7-4438-ad37-8962dc014536,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 03:50:42', 27, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94655', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'AudioSocket', 'bee77a7b-000d-47cd-81d9-d534d33c1053,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 03:51:25', 54, 54, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449788', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'AudioSocket', '2a785efb-4df0-45ce-be59-27ce474485a4,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 07:01:45', 104, 103, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'AudioSocket', '0ee6c83b-ccc4-4d79-9576-c3b0f2a3cd3b,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 07:08:44', 61, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '442587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'AudioSocket', '6ef5118e-79bd-409f-9374-4a02056c10d4,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 07:32:45', 132, 110, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '652875634', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'AudioSocket', '96ec78db-ef7e-4444-bb79-f46c6f4bfded,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 07:50:51', 139, 139, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '447685', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'AudioSocket', 'a3fbe624-43d6-4d4b-b12f-75e34d9ad651,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 08:05:54', 231, 231, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5224886', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'AudioSocket', '637bf074-cd68-4fda-8e66-c3b8ba2032af,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 08:15:11', 204, 204, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4445852', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000d', '', 'AudioSocket', '063c3ace-80db-4c1d-b946-407eae076f8c,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 08:56:13', 327, 326, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/99999999-00000036', '', 'AudioSocket', 'fbc7f564-2a3e-4f0e-9f41-56f47e572aad,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 09:23:35', 25, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000037', '', 'AudioSocket', 'a5fbe5b8-8e3c-40a1-b03e-8f4730afa98e,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 09:49:55', 48, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4494', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000038', '', 'AudioSocket', '1c2755cf-4f33-4214-94ec-26bc613041fb,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 16:06:00', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '64666', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000039', '', 'AudioSocket', '1bd95fa8-b98f-4dd0-ad98-c95f875f6281,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-21 16:07:43', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003a', '', 'AudioSocket', '2392ea2c-3793-4a26-9207-f363104729ec,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 16:09:45', 54, 54, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44988', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003b', '', 'AudioSocket', '1d93f549-959b-41b1-b8d3-058cd54929d2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 16:12:19', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '446678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', '', 'AudioSocket', 'b65f14ab-9dfa-4d41-a95e-e98365f97da4,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 16:14:05', 34, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003d', '', 'AudioSocket', '314058a8-570a-4f2b-b2f7-6793e23b1054,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 16:16:01', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8554226', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003e', '', 'AudioSocket', 'c2fe2f7a-5835-47e4-95cc-3ff6d8a5ffdd,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 16:17:05', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003f', '', 'AudioSocket', '1dc8ab7b-da27-4244-bd11-70e4ca3a2987,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 16:19:15', 62, 62, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '555555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000040', '', 'AudioSocket', 'a45fcad4-9670-472d-a678-cfd725b24588,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-21 16:20:46', 45, 45, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '775554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000f', '', 'AudioSocket', 'f740cdf9-afc2-4876-bf2a-54b0ea35933b,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 01:10:55', 59, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000010', '', 'AudioSocket', 'bde47b56-2d0a-44b3-aa94-938f376256af,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 01:35:44', 165, 119, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '79488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000011', '', 'AudioSocket', '155c075c-65c1-4e21-97ed-fb7cd8d44eb7,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 01:41:28', 117, 115, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4499488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000012', '', 'AudioSocket', 'ab54dbb7-7277-4b1e-9706-8b4e4aca898e,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 07:49:18', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '445579', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000013', '', 'AudioSocket', 'ee170ee5-c46b-4edc-a90f-0a9b8d6e72b9,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 08:00:25', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000014', '', 'AudioSocket', '7c0de071-9f64-4795-945c-23c1df5288be,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 08:32:58', 33, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000015', '', 'AudioSocket', '3f6bbc72-b768-4bc4-91e3-1e6d1a6efc3a,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 08:42:39', 13, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000016', '', 'AudioSocket', 'b3a4d389-7135-4d0f-891f-e268b8cf29ab,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 08:49:29', 15, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66666', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000017', '', 'AudioSocket', '9b99f543-eac9-42e4-a80d-f13af6f0fe09,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 08:51:15', 21, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '66666666', '15701670617', 'inbound-dialer', '\"\" <66666666>', 'PJSIP/66666666-00000041', '', 'AudioSocket', '2f6c4597-0749-4bfa-9133-31ace4e311e7,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-22 08:58:36', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '66666666', '15701670617', 'inbound-dialer', '\"\" <66666666>', 'PJSIP/66666666-00000042', '', 'AudioSocket', 'ed789d44-ed78-42b0-848b-f39ac7f51631,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-22 08:59:46', 2, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '999999', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000018', '', 'AudioSocket', '6b5b2c71-1626-418f-98e6-b4bbf9d51e54,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 09:01:28', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000043', '', 'AudioSocket', '37f2d5bb-5eee-4589-be8c-e5a6c944275f,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-22 09:02:08', 21, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4455228', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000019', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-22 09:08:07', 10, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9946478', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001a', '', 'AudioSocket', '23c6f7cc-db7c-43bf-ac28-17de62862714,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 09:08:33', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4495876', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001b', '', 'AudioSocket', '22e631b8-bb21-48e9-9836-1fdd2ecd8353,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 09:17:09', 24, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9946465', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001c', '', 'AudioSocket', 'c37cbb4c-20b2-482b-9d71-28b89e2b3a07,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 09:30:42', 34, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001d', '', 'AudioSocket', '13d161b2-89e0-41b4-9b0a-870053175a94,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 09:51:22', 11, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001e', '', 'AudioSocket', 'b3a61330-4f0a-40bb-b5cb-c38acbadfc19,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 09:55:32', 18, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000044', '', 'AudioSocket', 'f847818a-1523-415e-9a0c-11c788250973,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-22 10:28:59', 78, 71, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '99944885', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000001f', '', 'AudioSocket', 'd8e6bb67-1613-4a1c-b602-7296c5e267b2,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-22 12:41:53', 33, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000045', '', 'AudioSocket', '44158c63-8b39-45e0-9552-cc6c5214a7b6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-22 16:39:11', 37, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000046', '', 'AudioSocket', '6bcea882-90f1-40cc-a17b-0cbe03a18df2,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-22 17:12:22', 35, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-0000004a', '', 'AudioSocket', '19059fe0-df70-4281-b56a-0a89cb528d9d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-22 17:49:02', 35, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55636664', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000020', '', 'AudioSocket', 'f6a7b590-f5ec-40c4-a6e8-560710f774ab,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-23 01:56:48', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '123456', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000004b', '', 'AudioSocket', '73e3ac68-d3b0-437b-aade-4c291f686975,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-23 02:07:09', 56, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44495678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000021', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-23 02:41:00', 16, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '75757', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000022', '', 'AudioSocket', 'ace28762-29bd-4517-84da-ca7e705362fa,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-23 03:28:14', 13, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-0000004c', '', 'AudioSocket', 'e13f9942-f775-41f6-9d2e-9532dde0e1b7,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-23 03:54:05', 82, 79, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-0000004e', '', 'AudioSocket', 'fc383aa2-cf74-470d-9e0e-bc3e3d216bf1,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-23 07:44:07', 41, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-0000004f', '', 'AudioSocket', 'f49cc130-86cc-468b-a003-0da1748d9300,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-23 09:38:57', 45, 42, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000050', '', 'AudioSocket', '8c4693ad-3c6e-4176-8cf3-4399cc73e1c1,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-23 09:47:58', 30, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000051', '', 'AudioSocket', 'ef36a6c4-0d0d-439a-a922-4098f004a9d6,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-23 09:51:58', 53, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000052', '', 'AudioSocket', '4e8cf9c2-a623-466e-a11e-53b16965a40a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-23 09:56:38', 39, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4586', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000023', '', 'AudioSocket', '7c63002a-a517-4b20-aad3-37f765cf6c08,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:21:05', 19, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44452896', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000024', '', 'AudioSocket', 'b0e43a1a-1971-474c-b0a4-7944f4204899,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:25:00', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '444587', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000025', '', 'AudioSocket', '49671a20-b968-4192-93f2-0189ec7ecdf4,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:25:56', 32, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449785', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000026', '', 'AudioSocket', 'efbf8cdc-562e-4005-89a3-22146ce112fa,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:29:21', 14, 14, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '66655448', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000027', '', 'AudioSocket', '59a34b34-c8fb-45e6-ae87-9527703c1812,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:29:59', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4857645', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000028', '', 'AudioSocket', 'fa84d40a-f8f5-4023-9e82-a70dae772248,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:32:42', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4497658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000029', '', 'AudioSocket', '18e7083f-129c-4451-a6b1-7888ee79df61,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:34:18', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '448855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002a', '', 'AudioSocket', '34ad074c-a024-48c9-b55a-eeefc3d791ad,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:37:40', 162, 162, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4495678', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002b', '', 'AudioSocket', '621d837c-f519-45d6-b8ce-8286729ffc57,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:43:59', 51, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '749488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002c', '', 'AudioSocket', '4258ca08-925a-46e5-bb06-9cb333bade5a,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 02:46:43', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000053', '', 'AudioSocket', '8ca109bd-8565-4c50-9828-c1a84171e45d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 03:15:33', 120, 110, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000054', '', 'AudioSocket', '14b6100e-9716-4f5b-8e4a-d3b34921ae80,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 03:19:43', 49, 46, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15701670617', 'robot', 'outbound-dialer', '\"\" <15701670617>', 'PJSIP/66666666-00000055', '', 'AudioSocket', '7009d6e2-e012-4a34-b79f-3023a6f9e406,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 03:37:23', 51, 43, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'AudioSocket', 'a8bc149f-bbb6-4d07-9bbc-1bf86ef94e8b,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 07:23:06', 52, 49, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4448552', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000001', '', 'AudioSocket', '0ed28d0d-e78a-49e8-b9ca-1195e85b5fec,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 09:10:02', 111, 110, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4498885', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000002', '', 'AudioSocket', '2c27311d-7c94-4a5f-8994-f93779b0f4f4,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 09:12:44', 95, 95, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011112222', 'robot', 'outbound-dialer', '\"\" <15011112222>', 'PJSIP/66666666-00000056', '', 'AudioSocket', '4d60c1ad-e1ef-46ad-91e2-5a63b460c04d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 09:40:06', 55, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000003', '', 'AudioSocket', '8ce386a3-553c-42fc-a46c-d48c091ad83b,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:10:38', 59, 58, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '996558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000004', '', 'AudioSocket', '11e39b38-d5fb-407d-bf4b-e8c540e02adb,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:12:19', 78, 78, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44965', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000005', '', 'AudioSocket', 'a2189ad2-1909-42ac-91eb-4235c8443c60,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:28:52', 52, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000006', '', 'AudioSocket', 'f1752bed-7f77-47a0-a3bc-051da5ea5583,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:30:42', 8, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '558855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'AudioSocket', '9476af5b-ec91-43b6-88b7-4383abcff058,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:31:31', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '946647', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'AudioSocket', 'c3794551-e06a-40e0-8f87-4d4cde305c2a,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:31:48', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85436', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'AudioSocket', '4a0c967d-06a0-4116-8729-4fe0264cde31,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:54:59', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '77555548', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000a', '', 'AudioSocket', '0bfc18fc-1a25-4d34-a9b1-92728367aee8,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:55:19', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85542368', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000b', '', 'AudioSocket', '80648305-9861-42e1-bc4e-602b84d7dd2c,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:55:46', 8, 7, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44852', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000c', '', 'AudioSocket', 'cc90190c-f19f-41c3-9cdc-3e029292ff39,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:56:03', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888888', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000000e', '', 'AudioSocket', 'dfb0145f-2595-465a-91f6-3e61ec5ef749,host.docker.internal:8091', NULL, NULL, NULL, '2026-09-24 10:56:51', 9, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000057', '', 'AudioSocket', '4d3d3ed0-e0de-4d80-9814-3a404bcae5ea,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 14:59:23', 125, 124, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000058', '', 'AudioSocket', 'f2d50fbe-7e81-43d9-a4fc-25bf40ea5c10,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 16:12:08', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855522', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000059', '', 'AudioSocket', '3d51e6b1-5415-4d92-9abe-890f953aefad,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 16:12:51', 51, 51, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855426', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005a', '', 'AudioSocket', 'c4dd959a-0812-439b-adb7-cdc700184541,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 16:27:08', 29, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '0999466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005b', '', 'AudioSocket', '5f235f0c-e0fd-40f0-832e-21e219ab5e54,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 16:27:44', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9645', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005c', '', 'AudioSocket', '407e93d7-2e60-4362-8dbd-820dbbf6b4df,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 16:28:53', 12, 12, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '996445', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005d', '', 'AudioSocket', '26f113fc-ce07-49e3-8dbc-745af335b987,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 16:29:46', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4978', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005e', 'PJSIP/1001-0000005f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-09-24 16:30:18', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1001', 'outbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005e', '', 'Verbose', '1, \"外拨 PSTN: 1001\"', NULL, NULL, NULL, '2026-09-24 16:32:05', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1001', 'outbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000060', '', 'Verbose', '1, \"外拨 PSTN: 1001\"', NULL, NULL, NULL, '2026-09-24 16:33:04', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '479997', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000061', '', 'AudioSocket', 'a144ec53-7624-4780-b026-235f547b3650,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 16:43:24', 60, 60, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1001', 'outbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000062', '', 'Verbose', '1, \"外拨 PSTN: 1001\"', NULL, NULL, NULL, '2026-09-24 16:54:01', 57, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '854456', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000063', 'PJSIP/1001-00000064', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-24 18:50:45', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '854456', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000063', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-24 18:51:21', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888445', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000065', 'PJSIP/1001-00000066', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-24 18:51:30', 28, 28, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '888445', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000065', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-24 18:51:59', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000067', 'PJSIP/1001-00000068', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-24 18:52:06', 17, 17, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000067', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-24 18:52:24', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45548', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000069', 'PJSIP/1001-0000006a', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-24 19:34:40', 136, 135, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '45548', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000069', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-24 19:36:56', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '2222', '2222', 'outbound-dialer', '\"\" <2222>', 'PJSIP/1001-0000006b', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-24 19:37:17', 2, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006c', '', 'AudioSocket', '7c31c87a-b9a8-4981-9bd5-d608302a84ef,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-24 19:37:25', 61, 61, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5524586', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000072', 'PJSIP/1001-00000073', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 09:09:37', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5524586', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000072', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 09:10:03', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000074', '', 'AudioSocket', 'd38640d4-6d67-42dc-bbe7-7c85fa1319d1,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:17:01', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000075', '', 'AudioSocket', '00ce6d59-e761-46c7-843c-ec9312c091e3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:17:10', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '963245', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000076', '', 'AudioSocket', 'ec756f52-ec45-4ab6-939c-0c0e8d92cc6d,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:17:19', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '963245', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000077', '', 'AudioSocket', 'b56bf96f-8a0d-4a3e-8869-791ebd70816a,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:17:33', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1332445', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000078', '', 'AudioSocket', '180a0b73-dd62-4d10-a93b-e4ac2efc8438,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:17:45', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '965422', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000079', '', 'AudioSocket', '0484ad25-70c4-4ab4-91cc-813ddaa78ed1,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:18:23', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '554466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007a', '', 'AudioSocket', 'bbef387d-19e1-4442-b418-0570edd731b9,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:18:58', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007b', '', 'AudioSocket', 'd786bab9-c437-43b5-9a09-07cf78d77935,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 09:20:58', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5446655', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007c', 'PJSIP/1001-0000007d', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 09:34:19', 110, 110, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5446655', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007c', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 09:36:10', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8745', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007e', 'PJSIP/1001-0000007f', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 09:58:35', 380, 380, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8745', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000007e', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 10:04:56', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449488', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000080', 'PJSIP/1001-00000081', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 10:41:53', 191, 191, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '1499448', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000082', 'PJSIP/1001-00000083', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 10:51:08', 37, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4449994', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000084', 'PJSIP/1001-00000085', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 11:05:03', 69, 69, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4494994', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000086', 'PJSIP/1001-00000087', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 11:21:14', 89, 89, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44949', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000088', 'PJSIP/1001-00000089', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 11:32:50', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44949', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000088', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 11:33:37', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4445', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008a', 'PJSIP/1001-0000008b', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 11:33:52', 154, 154, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '775', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008c', 'PJSIP/1001-0000008d', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 11:36:35', 30, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '775', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008c', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 11:37:06', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4497658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008e', 'PJSIP/1001-0000008f', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 16:53:42', 12, 12, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '885466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000090', 'PJSIP/1001-00000091', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 16:56:55', 41, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '885466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000090', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 16:57:37', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '87456', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000092', 'PJSIP/1001-00000093', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 17:12:48', 90, 90, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '875361', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000094', 'PJSIP/1001-00000095', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 17:15:28', 23, 23, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5554889', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000096', 'PJSIP/1001-00000097', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 17:24:45', 14, 14, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8852436', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000098', 'PJSIP/1001-00000099', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 17:25:22', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8852436', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000098', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 17:25:42', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '997664', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009a', 'PJSIP/1001-0000009b', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 17:26:21', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '997664', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009a', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 17:26:45', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009c', '', 'AudioSocket', 'f17b2897-60e8-4b09-9045-9b09c6358b74,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-25 17:51:04', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85426', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009d', 'PJSIP/1001-0000009e', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 17:52:32', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8742369', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009f', 'PJSIP/1001-000000a0', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 17:53:33', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', 'PJSIP/1001-00000001', 'Dial', 'PJSIP/1001,30,g', NULL, NULL, NULL, '2026-09-25 19:28:32', 39, 39, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000000', '', 'Hangup', '', NULL, NULL, NULL, '2026-09-25 19:29:12', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000002', '', 'AudioSocket', '171c8d9a-16eb-4047-9ae9-400c74ac2925,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-29 01:14:50', 28, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000003', '', 'AudioSocket', '35c147e9-e898-4a7a-b532-f6560f8e4a47,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-29 01:15:51', 41, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000004', '', 'AudioSocket', '2d6d069c-a8a7-45ab-862c-3b7f2d3ac8f3,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-29 01:16:43', 63, 63, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000005', '', 'AudioSocket', '5eda1ea3-5fc6-42db-a9af-338853a52bbb,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-29 01:19:12', 23, 22, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000006', '', 'AudioSocket', '0f8330f6-cab5-4ea3-ba1a-004a9bc6dbdc,127.0.0.1:8091', NULL, NULL, NULL, '2026-09-29 01:20:27', 82, 82, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '554225', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000007', '', 'AudioSocket', 'bc3c4cc2-19d9-4199-8e3d-d1788ea5a158,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-03 16:39:40', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '885542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000008', '', 'AudioSocket', 'daadc689-3637-4be8-88d2-1e656276fbfd,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-03 16:40:43', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '87442256', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000009', '', 'AudioSocket', 'da0b5b5b-af3d-45bb-ae9a-5bea298fbfb7,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-03 16:41:28', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '58443954', '58443954', 'outbound-dialer', '\"\" <58443954>', 'PJSIP/1001-0000000c', '', 'Hangup', '', NULL, NULL, NULL, '2026-10-05 05:53:28', 1, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '88544', 'outbound-dialer', '\"\" <1001>', 'PJSIP/1001-0000000e', 'PJSIP/88888888-0000000f', 'Dial', 'PJSIP/88544@88888888,60,g', NULL, NULL, NULL, '2026-10-05 06:22:02', 28, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '555422548', 'outbound-dialer', '\"\" <1001>', 'PJSIP/1001-00000010', 'PJSIP/88888888-00000011', 'Dial', 'PJSIP/555422548@88888888,60,g', NULL, NULL, NULL, '2026-10-05 06:23:41', 14, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '8524888', '8524888', 'outbound-dialer', '\"\" <8524888>', 'PJSIP/1001-00000012', 'PJSIP/99999999-00000013', 'Dial', 'PJSIP/8524888@99999999,61,g', NULL, NULL, NULL, '2026-10-05 06:25:02', 13, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '774625', 'outbound-dialer', '\"\" <1001>', 'PJSIP/1001-00000014', 'PJSIP/88888888-00000015', 'Dial', 'PJSIP/774625@88888888,60,g', NULL, NULL, NULL, '2026-10-05 06:25:43', 5, 0, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '4559984522', 'outbound-dialer', '\"\" <1001>', 'PJSIP/1001-00000016', 'PJSIP/99999999-00000017', 'Dial', 'PJSIP/4559984522@99999999,61,g', NULL, NULL, NULL, '2026-10-05 07:58:28', 7, 4, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '4559984522', 'outbound-dialer', '\"\" <1001>', 'PJSIP/1001-00000016', '', 'Hangup', '', NULL, NULL, NULL, '2026-10-05 07:58:35', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '854998', '854998', 'outbound-dialer', '\"\" <854998>', 'PJSIP/1001-00000018', 'PJSIP/99999999-00000019', 'Dial', 'PJSIP/854998@99999999,61,g', NULL, NULL, NULL, '2026-10-05 07:58:38', 4, 2, '4', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '854998', '854998', 'outbound-dialer', '\"\" <854998>', 'PJSIP/1001-00000018', '', 'Hangup', '', NULL, NULL, NULL, '2026-10-05 07:58:42', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '46514', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000024', '', 'AudioSocket', 'd8d9a863-a573-443a-a9b1-f81a8e393754,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-07 11:18:53', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '546465', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000025', '', 'AudioSocket', 'd272385c-5138-4594-8068-43d06d0ac177,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-07 11:29:43', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449946', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000026', 'PJSIP/1001-00000027', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 11:41:17', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85525', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000028', 'PJSIP/1001-00000029', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 11:49:24', 36, 36, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002a', 'PJSIP/1001-0000002b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 11:54:19', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002c', 'PJSIP/1001-0000002d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 13:03:56', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85544', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000002e', 'PJSIP/88888888-0000002f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 13:38:37', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '555', '555', 'outbound-dialer', '\"\" <555>', 'PJSIP/1001-00000030', 'PJSIP/88888888-00000031', 'Dial', 'PJSIP/555@88888888,60,g', NULL, NULL, NULL, '2026-10-07 13:39:20', 13, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '555', '555', 'outbound-dialer', '\"\" <555>', 'PJSIP/1001-00000030', '', 'Hangup', '', NULL, NULL, NULL, '2026-10-07 13:39:34', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '547961455', '547961455', 'outbound-dialer', '\"\" <547961455>', 'PJSIP/1001-00000032', 'PJSIP/88888888-00000033', 'Dial', 'PJSIP/547961455@88888888,60,g', NULL, NULL, NULL, '2026-10-07 13:39:54', 11, 8, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8855466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000034', 'PJSIP/1001-00000035', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 13:40:39', 26, 26, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '554458', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000036', 'PJSIP/88888888-00000037', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 13:50:59', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000038', 'PJSIP/1001-00000039', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 13:52:36', 30, 30, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8852', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003a', '', 'AudioSocket', '6ed9b1d4-bb28-41ce-91ec-8fc83155895f,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-07 13:54:50', 70, 70, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855449', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003b', '', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 13:57:05', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003c', '', 'AudioSocket', 'c17a504f-39aa-4e78-9b94-b7a3d86d1d38,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-07 14:32:21', 28, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44949', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003d', 'PJSIP/88888888-0000003e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 14:57:33', 28, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '854255', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000003f', 'PJSIP/88888888-00000040', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 15:29:44', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000041', 'PJSIP/1001-00000042', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 15:34:47', 37, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000043', 'PJSIP/88888888-00000044', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 15:36:38', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8522', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000045', 'PJSIP/88888888-00000046', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 15:49:23', 52, 52, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85554', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000047', 'PJSIP/88888888-00000048', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-07 15:58:01', 56, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44958', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000049', 'PJSIP/88888888-0000004a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 12:51:17', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '885542', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004b', 'PJSIP/88888888-0000004c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 13:10:46', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '823644', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004d', 'PJSIP/88888888-0000004e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 13:11:39', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000004f', '', 'AudioSocket', 'c3e36c10-8a10-4ae6-9757-9f317f05c976,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-08 13:13:13', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '74266', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000050', 'PJSIP/88888888-00000051', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 13:13:46', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '74266', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000050', 'PJSIP/1001-00000052', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 13:14:20', 16, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '558846', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000053', 'PJSIP/88888888-00000054', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 14:06:18', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8552222255', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000055', 'PJSIP/1001-00000056', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 14:19:22', 26, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '885446', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000057', 'PJSIP/88888888-00000058', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 14:22:53', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85554226', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000059', 'PJSIP/88888888-0000005a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 14:26:47', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8554442', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005b', 'PJSIP/88888888-0000005c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 14:45:54', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '84268', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005d', 'PJSIP/88888888-0000005e', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:10:46', 34, 34, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8542266', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000005f', 'PJSIP/88888888-00000060', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:17:00', 35, 35, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '951357', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000061', 'PJSIP/88888888-00000062', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:32:26', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '85264', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000063', 'PJSIP/1001-00000064', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:33:52', 40, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '255846', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000065', 'PJSIP/1001-00000066', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:35:06', 37, 37, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8426589', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000067', 'PJSIP/1001-00000068', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:36:26', 32, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '9437', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000069', 'PJSIP/88888888-0000006a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:37:59', 27, 27, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '73546', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006b', 'PJSIP/88888888-0000006c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:38:55', 22, 22, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '73546', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000006b', 'PJSIP/88888888-0000006d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:39:30', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '54698', '54698', 'outbound-dialer', '\"\" <54698>', 'PJSIP/1001-0000006e', 'PJSIP/99999999-0000006f', 'Dial', 'PJSIP/54698@99999999,61,g', NULL, NULL, NULL, '2026-10-08 15:41:04', 34, 32, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '54698', '54698', 'outbound-dialer', '\"\" <54698>', 'PJSIP/1001-0000006e', '', 'Hangup', '', NULL, NULL, NULL, '2026-10-08 15:41:39', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '1001', '8855555', 'outbound-dialer', '\"\" <1001>', 'PJSIP/1001-00000070', 'PJSIP/99999999-00000071', 'Dial', 'PJSIP/8855555@99999999,61,g', NULL, NULL, NULL, '2026-10-08 15:41:58', 13, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15011228852', 'robot', 'outbound-dialer', '\"\" <15011228852>', 'PJSIP/99999999-00000072', 'PJSIP/99999999-00000073', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-08 15:43:28', 43, 41, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000074', '', 'AudioSocket', '9cf6f736-0bae-46cd-8ec8-20974691e77b,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-09 04:32:20', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000075', '', 'AudioSocket', '28411dcf-d50b-4695-9a93-3e650b7898fa,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-09 04:32:42', 6, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000076', '', 'AudioSocket', '3e48bde4-f277-4a99-bf81-6b5262010b16,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-09 07:25:38', 161, 161, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000077', '', 'AudioSocket', '2ddb2796-43ff-4079-8204-ee710d7fa53d,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-09 08:11:49', 43, 43, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000078', '', 'AudioSocket', 'f2ece6d4-caea-4292-bac1-8f2fbe40eddf,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 03:14:53', 56, 56, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '12200000416', '12200000416', 'inbound-dialer', '\"\" <12200000416>', 'PJSIP/12200000416-00000079', '', 'AudioSocket', '1237d027-ebe2-4ad6-a4fd-d8167e964261,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 08:15:50', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '85422', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000007a', '', 'AudioSocket', 'f6ca68bc-08e5-4625-b0c5-71a658fe462d,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 12:22:56', 44, 44, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '85422', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000007b', '', 'AudioSocket', 'e834eb24-76e2-4ef5-9371-99222d99d68a,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 12:29:06', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8852', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000007c', '', 'AudioSocket', '4f9737a2-63c7-456f-ab20-421a314bf5cc,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 12:44:37', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '4862', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000007d', '', 'AudioSocket', '232d4d0b-edc0-48f5-b90f-ee483ec58555,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 13:09:29', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '852456', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000007e', '', 'AudioSocket', 'dc4685e9-75a8-4f10-b389-c93f3c1a7388,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 13:25:54', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '852244', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000007f', '', 'AudioSocket', '0dea7978-e255-4e40-97dc-d232726e00b1,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 13:36:03', 15, 15, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '852456', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000080', '', 'AudioSocket', 'a83d9259-4c25-4be6-8476-5ddefa9588a0,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 14:41:44', 6, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '884445', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000081', '', 'AudioSocket', '20445355-161d-49b6-a54f-7c1f163a2bb9,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 14:44:09', 47, 47, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '845663', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000082', '', 'AudioSocket', '2d33505c-c220-4066-ba3a-eaba5b04b6fb,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 14:50:42', 75, 75, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '852446', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000083', '', 'AudioSocket', '1815daf9-1d82-4dd7-9e95-a38506e6909a,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 14:53:47', 53, 53, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '8555555', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000084', '', 'AudioSocket', '209f0db6-e40e-47fb-8008-0e98889f546e,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 14:58:49', 28, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '453697', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000085', '', 'AudioSocket', 'b58ebbac-a4e4-4f50-83c0-d9e386efe100,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 15:31:58', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '85224', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000086', 'PJSIP/99999999-00000087', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 15:39:14', 36, 36, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '85224', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000086', 'PJSIP/1001-00000088', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 15:40:52', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '455666', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-00000089', 'PJSIP/1001-0000008a', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 15:58:27', 28, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '85445', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000008b', 'PJSIP/1001-0000008c', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 16:21:02', 40, 40, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '88888888', '85445', 'inbound-dialer', '\"\" <88888888>', 'PJSIP/88888888-0000008d', '', 'AudioSocket', 'c07e26f5-383d-4af8-8b64-a575a318fd7a,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 16:21:56', 5, 5, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '44997', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000008e', 'PJSIP/1001-0000008f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 16:50:24', 28, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88455', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000090', 'PJSIP/1001-00000091', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 17:07:22', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '855466', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000092', 'PJSIP/1001-00000093', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 17:23:21', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000094', 'PJSIP/1001-00000095', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 17:26:42', 20, 20, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000094', 'PJSIP/1001-00000096', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 17:27:08', 1, 1, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '49568', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000094', 'PJSIP/1001-00000097', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 17:27:36', 24, 24, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '449498', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-00000098', 'PJSIP/1001-00000099', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 17:33:24', 20, 20, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '7526984', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009a', 'PJSIP/1001-0000009b', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 17:43:55', 33, 33, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8845267', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009c', 'PJSIP/1001-0000009d', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 18:13:32', 31, 31, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '88756', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-0000009e', 'PJSIP/1001-0000009f', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 18:25:51', 16, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4948', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a0', 'PJSIP/1001-000000a1', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 18:51:38', 29, 28, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4658', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a3', 'PJSIP/1001-000000a4', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:07:25', 18, 18, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '8454545', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a5', 'PJSIP/1001-000000a6', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:08:18', 10, 10, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '46765', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a7', 'PJSIP/1001-000000a8', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:20:54', 16, 16, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '5555', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000a9', 'PJSIP/1001-000000aa', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:21:41', 25, 25, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ab', 'PJSIP/1001-000000ac', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:24:51', 23, 23, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '55558', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ab', 'PJSIP/1001-000000ad', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:25:20', 4, 4, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4499', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000ae', 'PJSIP/1001-000000af', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:29:06', 19, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '94652', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b0', 'PJSIP/1001-000000b1', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 19:36:31', 20, 19, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '497968', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b2', 'PJSIP/1001-000000b3', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:04:24', 21, 21, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '854226', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b4', 'PJSIP/1001-000000b5', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:05:49', 17, 17, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4679', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b6', 'PJSIP/1001-000000b7', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:25:24', 13, 13, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4679', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b6', 'PJSIP/1001-000000b8', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:25:46', 2, 2, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4679', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b6', 'PJSIP/1001-000000b9', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:26:05', 1, 1, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '4679', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000b6', 'PJSIP/1001-000000ba', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:26:11', 1, 1, '0', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '75268', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000bb', 'PJSIP/1001-000000bc', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:38:16', 29, 29, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '99999999', '84552', 'inbound-dialer', '\"\" <99999999>', 'PJSIP/99999999-000000bd', 'PJSIP/1001-000000be', 'Queue', 'supporttest01,cn,,,10', NULL, NULL, NULL, '2026-10-10 20:40:03', 11, 11, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '15111228852', 'robot', 'outbound-dialer', '\"\" <15111228852>', 'PJSIP/99999999-000000bf', '', 'AudioSocket', 'c59ea4b6-a5f3-40ce-99f2-4253fc2404c8,127.0.0.1:8091', NULL, NULL, NULL, '2026-10-10 20:42:24', 11, 9, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '555444', '555444', 'outbound-dialer', '\"\" <555444>', 'PJSIP/1001-000000c0', 'PJSIP/99999999-000000c1', 'Dial', 'PJSIP/555444@99999999,61,g', NULL, NULL, NULL, '2026-10-10 20:43:04', 9, 6, '8', '3', NULL, NULL, NULL, NULL, NULL);
INSERT INTO `cdr` VALUES ('', '555444', '555444', 'outbound-dialer', '\"\" <555444>', 'PJSIP/1001-000000c0', '', 'Hangup', '', NULL, NULL, NULL, '2026-10-10 20:43:13', 0, 0, '8', '3', NULL, NULL, NULL, NULL, NULL);

-- ----------------------------
-- Table structure for extensions
-- ----------------------------
DROP TABLE IF EXISTS `extensions`;
CREATE TABLE `extensions`  (
  `id` bigint(0) NOT NULL AUTO_INCREMENT,
  `context` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `exten` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `priority` int(0) NOT NULL,
  `app` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `appdata` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `context`(`context`, `exten`, `priority`) USING BTREE,
  UNIQUE INDEX `id`(`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for iaxfriends
-- ----------------------------
DROP TABLE IF EXISTS `iaxfriends`;
CREATE TABLE `iaxfriends`  (
  `id` int(0) NOT NULL AUTO_INCREMENT,
  `name` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `type` enum('friend','user','peer') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `username` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailbox` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `secret` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dbsecret` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `context` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `regcontext` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `host` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `ipaddr` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `port` int(0) NULL DEFAULT NULL,
  `defaultip` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sourceaddress` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mask` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `regexten` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `regseconds` int(0) NULL DEFAULT NULL,
  `accountcode` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mohinterpret` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mohsuggest` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `inkeys` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `outkeys` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `language` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callerid` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `cid_number` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sendani` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `fullname` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `trunk` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `auth` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `maxauthreq` int(0) NULL DEFAULT NULL,
  `requirecalltoken` enum('yes','no','auto') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `encryption` enum('yes','no','aes128') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `transfer` enum('yes','no','mediaonly') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `jitterbuffer` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `forcejitterbuffer` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `disallow` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `codecpriority` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualify` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualifysmoothing` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualifyfreqok` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualifyfreqnotok` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `timezone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `adsi` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `amaflags` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `setvar` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `name`(`name`) USING BTREE,
  INDEX `iaxfriends_name`(`name`) USING BTREE,
  INDEX `iaxfriends_name_host`(`name`, `host`) USING BTREE,
  INDEX `iaxfriends_name_ipaddr_port`(`name`, `ipaddr`, `port`) USING BTREE,
  INDEX `iaxfriends_ipaddr_port`(`ipaddr`, `port`) USING BTREE,
  INDEX `iaxfriends_host_port`(`host`, `port`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for meetme
-- ----------------------------
DROP TABLE IF EXISTS `meetme`;
CREATE TABLE `meetme`  (
  `bookid` int(0) NOT NULL AUTO_INCREMENT,
  `confno` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `starttime` datetime(0) NULL DEFAULT NULL,
  `endtime` datetime(0) NULL DEFAULT NULL,
  `pin` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `adminpin` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `opts` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `adminopts` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `recordingfilename` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `recordingformat` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `maxusers` int(0) NULL DEFAULT NULL,
  `members` int(0) NOT NULL,
  PRIMARY KEY (`bookid`) USING BTREE,
  INDEX `meetme_confno_start_end`(`confno`, `starttime`, `endtime`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for musiconhold
-- ----------------------------
DROP TABLE IF EXISTS `musiconhold`;
CREATE TABLE `musiconhold`  (
  `name` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `mode` enum('custom','files','mp3nb','quietmp3nb','quietmp3','playlist') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `directory` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `application` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `digit` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sort` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `format` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `stamp` datetime(0) NULL DEFAULT NULL,
  `loop_last` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  PRIMARY KEY (`name`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for musiconhold_entry
-- ----------------------------
DROP TABLE IF EXISTS `musiconhold_entry`;
CREATE TABLE `musiconhold_entry`  (
  `name` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `position` int(0) NOT NULL,
  `entry` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  PRIMARY KEY (`name`, `position`) USING BTREE,
  CONSTRAINT `fk_musiconhold_entry_name_musiconhold` FOREIGN KEY (`name`) REFERENCES `musiconhold` (`name`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_aors
-- ----------------------------
DROP TABLE IF EXISTS `ps_aors`;
CREATE TABLE `ps_aors`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `contact` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `default_expiration` int(0) NULL DEFAULT NULL,
  `mailboxes` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `max_contacts` int(0) NULL DEFAULT NULL,
  `minimum_expiration` int(0) NULL DEFAULT NULL,
  `remove_existing` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualify_frequency` int(0) NULL DEFAULT NULL,
  `authenticate_qualify` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `maximum_expiration` int(0) NULL DEFAULT NULL,
  `outbound_proxy` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `support_path` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualify_timeout` float NULL DEFAULT NULL,
  `voicemail_extension` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `remove_unavailable` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualify_2xx_only` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_aors_id`(`id`) USING BTREE,
  INDEX `ps_aors_qualifyfreq_contact`(`qualify_frequency`, `contact`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ps_aors
-- ----------------------------
INSERT INTO `ps_aors` VALUES ('1001', NULL, NULL, NULL, 1, 300, '0', 20, NULL, 1800, NULL, NULL, 2, NULL, '0', NULL, NULL, 1, '2026-09-16 23:29:27', 1, '2026-09-16 23:29:27', 0);
INSERT INTO `ps_aors` VALUES ('1002', NULL, NULL, NULL, 1, 300, '0', 20, NULL, 1800, NULL, NULL, 2, NULL, '0', NULL, NULL, 1, '2026-10-06 15:26:36', 1, '2026-10-06 15:26:36', 0);
INSERT INTO `ps_aors` VALUES ('12200000416', 'sip:8.130.121.184:52026', NULL, NULL, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-09-16 23:30:27', 1, '2026-09-29 09:14:20', 0);
INSERT INTO `ps_aors` VALUES ('66666666', 'sip:106.35.221.151:5060', NULL, NULL, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-09-21 17:31:40', 1, '2026-09-21 17:31:40', 0);
INSERT INTO `ps_aors` VALUES ('88888888', 'sip:121.57.170.8:5060', NULL, NULL, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-05-19 11:45:05', 1, '2026-05-19 11:45:06', 0);
INSERT INTO `ps_aors` VALUES ('99999999', 'sip:106.35.221.151:5060', NULL, NULL, 2, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-05-19 11:45:05', 1, '2026-08-02 19:14:41', 0);

-- ----------------------------
-- Table structure for ps_asterisk_publications
-- ----------------------------
DROP TABLE IF EXISTS `ps_asterisk_publications`;
CREATE TABLE `ps_asterisk_publications`  (
  `id` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `devicestate_publish` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailboxstate_publish` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `device_state` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `device_state_filter` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailbox_state` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailbox_state_filter` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_asterisk_publications_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_auths
-- ----------------------------
DROP TABLE IF EXISTS `ps_auths`;
CREATE TABLE `ps_auths`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `auth_type` enum('md5','userpass','google_oauth') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `nonce_lifetime` int(0) NULL DEFAULT NULL,
  `md5_cred` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `password` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `realm` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `username` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `refresh_token` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `oauth_clientid` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `oauth_secret` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `password_digest` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `supported_algorithms_uas` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `supported_algorithms_uac` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_auths_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ps_auths
-- ----------------------------
INSERT INTO `ps_auths` VALUES ('1001', 'userpass', NULL, NULL, 'qweasdzxc123456iopjkl', NULL, '1001', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-09-16 23:29:27', 1, '2026-09-16 23:29:27', 0);
INSERT INTO `ps_auths` VALUES ('1002', 'userpass', NULL, NULL, 'sdfds231@!s.S', NULL, '1002', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-10-06 15:26:37', 1, '2026-10-06 15:26:37', 0);
INSERT INTO `ps_auths` VALUES ('2033110455926525952', 'userpass', NULL, NULL, '123test', NULL, 'test', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-05-19 11:45:32', 1, '2026-05-19 11:45:32', 0);
INSERT INTO `ps_auths` VALUES ('2033721037100830720', 'userpass', NULL, NULL, 'test123', NULL, 'test', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-05-19 11:45:32', 1, '2026-05-19 11:45:32', 0);
INSERT INTO `ps_auths` VALUES ('2101967587846180864', 'userpass', NULL, NULL, '123test', NULL, 'test', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1, '2026-09-21 17:31:40', 1, '2026-09-21 17:31:40', 0);

-- ----------------------------
-- Table structure for ps_contacts
-- ----------------------------
DROP TABLE IF EXISTS `ps_contacts`;
CREATE TABLE `ps_contacts`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `uri` varchar(511) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `expiration_time` bigint(0) NULL DEFAULT NULL,
  `qualify_frequency` int(0) NULL DEFAULT NULL,
  `outbound_proxy` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `path` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL,
  `user_agent` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualify_timeout` float NULL DEFAULT NULL,
  `reg_server` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `authenticate_qualify` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `via_addr` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `via_port` int(0) NULL DEFAULT NULL,
  `call_id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `endpoint` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `prune_on_boot` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualify_2xx_only` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  UNIQUE INDEX `id`(`id`) USING BTREE,
  UNIQUE INDEX `ps_contacts_uq`(`id`, `reg_server`) USING BTREE,
  INDEX `ps_contacts_id`(`id`) USING BTREE,
  INDEX `ps_contacts_qualifyfreq_exp`(`qualify_frequency`, `expiration_time`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ps_contacts
-- ----------------------------
INSERT INTO `ps_contacts` VALUES ('99999999^3B@b0928f8cda02654a93882c95e67c494d', 'sip:99999999@121.57.170.81:1117', 1791712180, 0, '', '', 'PortSIP UC Client iOS - v12.4.1', 3, '', 'no', '192.168.2.7', 5960, 'i3gM1lvE6gugES-UhTsNzA..', '99999999', 'no', 'false', NULL, 1, '2026-10-11 17:41:59', 1, '2026-10-11 17:48:10', 0);
INSERT INTO `ps_contacts` VALUES ('1001^3B@ae2be85455deb9c3180e75f2e4046166', 'sip:1001@121.57.170.81:4675^3Brinstance=bcacf12ea546c40c', 1791713527, 20, '', '', 'eyeBeam release 1011d stamp 40820', 2, '', 'no', '192.168.2.17', 44112, 'MzRmZGZiZjk5YTQ4MzE1ZTgyYmIxYmNhZGRiNDA4ZGY.', '1001', 'no', 'false', NULL, 1, '2026-10-11 17:42:07', 1, '2026-10-11 17:42:07', 0);
INSERT INTO `ps_contacts` VALUES ('88888888^3B@29c42e7a2d3c2f97ec3c55b33f961dfe', 'sip:88888888@121.57.170.81:4966', 1791712171, 0, '', '', 'PortSIP UC Client iOS - v12.4.1', 3, '', 'no', '192.168.2.15', 5960, '4cQenI9uM687EE1vkRJgUQ..', '88888888', 'no', 'false', NULL, 1, '2026-10-11 17:42:36', 1, '2026-10-11 17:48:01', 0);

-- ----------------------------
-- Table structure for ps_domain_aliases
-- ----------------------------
DROP TABLE IF EXISTS `ps_domain_aliases`;
CREATE TABLE `ps_domain_aliases`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `domain` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_domain_aliases_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_endpoint_id_ips
-- ----------------------------
DROP TABLE IF EXISTS `ps_endpoint_id_ips`;
CREATE TABLE `ps_endpoint_id_ips`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `endpoint` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `match` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `srv_lookups` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `match_header` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `match_request_uri` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_endpoint_id_ips_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ps_endpoint_id_ips
-- ----------------------------
INSERT INTO `ps_endpoint_id_ips` VALUES ('12200000416', '12200000416', '8.130.121.184', 'no', NULL, NULL, NULL, 1, '2026-09-16 23:30:27', 1, '2026-09-29 09:14:20', 0);
INSERT INTO `ps_endpoint_id_ips` VALUES ('66666666', '66666666', '106.35.221.151', 'no', NULL, NULL, NULL, 1, '2026-09-21 17:31:40', 1, '2026-09-21 17:31:40', 0);
INSERT INTO `ps_endpoint_id_ips` VALUES ('88888888', '88888888', '121.57.170.8', 'no', NULL, NULL, NULL, 1, '2026-05-19 11:46:07', 1, '2026-05-19 11:46:08', 0);
INSERT INTO `ps_endpoint_id_ips` VALUES ('99999999', '99999999', '106.35.221.151', 'no', NULL, NULL, NULL, 1, '2026-05-19 11:46:07', 1, '2026-08-02 19:14:41', 0);

-- ----------------------------
-- Table structure for ps_endpoints
-- ----------------------------
DROP TABLE IF EXISTS `ps_endpoints`;
CREATE TABLE `ps_endpoints`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `business_type` enum('attend','line') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '端点类型',
  `transport` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `aors` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `auth` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `context` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `disallow` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `direct_media` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `connected_line_method` enum('invite','reinvite','update') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `direct_media_method` enum('invite','reinvite','update') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `direct_media_glare_mitigation` enum('none','outgoing','incoming') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `disable_direct_media_on_nat` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtmf_mode` enum('rfc4733','inband','info','auto','auto_info') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `external_media_address` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `force_rport` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `ice_support` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `identify_by` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailboxes` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `moh_suggest` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `outbound_auth` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `outbound_proxy` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rewrite_contact` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rtp_ipv6` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rtp_symmetric` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_diversion` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_pai` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_rpid` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `timers_min_se` int(0) NULL DEFAULT NULL,
  `timers` enum('forced','no','required','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `timers_sess_expires` int(0) NULL DEFAULT NULL,
  `callerid` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callerid_privacy` enum('allowed_not_screened','allowed_passed_screened','allowed_failed_screened','allowed','prohib_not_screened','prohib_passed_screened','prohib_failed_screened','prohib','unavailable') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callerid_tag` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `100rel` enum('no','required','peer_supported','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `aggregate_mwi` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `trust_id_inbound` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `trust_id_outbound` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `use_ptime` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `use_avpf` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `media_encryption` enum('no','sdes','dtls') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `inband_progress` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `call_group` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `pickup_group` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `named_call_group` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `named_pickup_group` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `device_state_busy_at` int(0) NULL DEFAULT NULL,
  `fax_detect` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `t38_udptl` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `t38_udptl_ec` enum('none','fec','redundancy') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `t38_udptl_maxdatagram` int(0) NULL DEFAULT NULL,
  `t38_udptl_nat` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `t38_udptl_ipv6` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tone_zone` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `language` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `one_touch_recording` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `record_on_feature` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `record_off_feature` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rtp_engine` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow_transfer` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow_subscribe` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sdp_owner` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sdp_session` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tos_audio` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tos_video` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sub_min_expiry` int(0) NULL DEFAULT NULL,
  `from_domain` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `from_user` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mwi_from_user` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_verify` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_rekey` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_cert_file` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_private_key` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_cipher` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_ca_file` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_ca_path` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_setup` enum('active','passive','actpass') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `srtp_tag_32` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `media_address` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `redirect_method` enum('user','uri_core','uri_pjsip') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `set_var` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL,
  `cos_audio` int(0) NULL DEFAULT NULL,
  `cos_video` int(0) NULL DEFAULT NULL,
  `message_context` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `force_avp` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `media_use_received_transport` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `accountcode` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `user_eq_phone` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `moh_passthrough` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `media_encryption_optimistic` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rpid_immediate` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `g726_non_standard` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rtp_keepalive` int(0) NULL DEFAULT NULL,
  `rtp_timeout` int(0) NULL DEFAULT NULL,
  `rtp_timeout_hold` int(0) NULL DEFAULT NULL,
  `bind_rtp_to_media_address` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `voicemail_extension` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mwi_subscribe_replaces_unsolicited` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `deny` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `permit` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `acl` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contact_deny` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contact_permit` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contact_acl` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `subscribe_context` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `fax_detect_timeout` int(0) NULL DEFAULT NULL,
  `contact_user` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `preferred_codec_only` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `asymmetric_rtp_codec` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rtcp_mux` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow_overlap` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `refer_blind_progress` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `notify_early_inuse_ringing` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `max_audio_streams` int(0) NULL DEFAULT NULL,
  `max_video_streams` int(0) NULL DEFAULT NULL,
  `webrtc` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_fingerprint` enum('SHA-1','SHA-256') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `incoming_mwi_mailbox` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `bundle` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtls_auto_generate_cert` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `follow_early_media_fork` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `accept_multiple_sdp_answers` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `suppress_q850_reason_headers` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `trust_connected_line` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_connected_line` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `ignore_183_without_sdp` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `codec_prefs_incoming_offer` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `codec_prefs_outgoing_offer` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `codec_prefs_incoming_answer` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `codec_prefs_outgoing_answer` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `stir_shaken` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_history_info` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow_unauthenticated_options` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `t38_bind_udptl_to_media_address` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `geoloc_incoming_call_profile` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `geoloc_outgoing_call_profile` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `incoming_call_offer_pref` enum('local','local_first','remote','remote_first') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `outgoing_call_offer_pref` enum('local','local_merge','local_first','remote','remote_merge','remote_first') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `stir_shaken_profile` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `security_negotiation` enum('no','mediasec') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `security_mechanisms` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_aoc` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `overlap_context` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tenantid` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT '000000',
  `suppress_moh_on_sendonly` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `add_zero` tinyint(1) NULL DEFAULT 0 COMMENT '外地号是否需要加0',
  `prefix` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '呼叫前缀',
  `ownership` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '线路归属地',
  `wait_answer_seconds` int(0) NULL DEFAULT 60 COMMENT '等待接听时长（秒）',
  `mobile_phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '坐席绑定手机号（纯手机坐席/分机坐席手机接听模式）',
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_endpoints_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ps_endpoints
-- ----------------------------
INSERT INTO `ps_endpoints` VALUES ('1001', 'attend', 'transport-udp', '1001', '1001', 'outbound-dialer', 'all', 'ulaw,alaw,g729,gsm', 'no', NULL, NULL, NULL, NULL, 'rfc4733', NULL, 'yes', 'no', NULL, NULL, NULL, NULL, NULL, 'yes', NULL, 'yes', NULL, NULL, NULL, NULL, 'no', NULL, '1001', NULL, NULL, NULL, NULL, 'no', 'no', 'no', 'no', 'no', 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', 'no', '2026-09-16 23:29:27', '2026-09-16 23:29:27', 0, NULL, NULL, 60, '15012345412', NULL, 1, 1, 0);
INSERT INTO `ps_endpoints` VALUES ('1002', 'attend', 'transport-udp', '1002', '1002', 'outbound-dialer', 'all', 'ulaw,alaw,g729,gsm', 'no', NULL, NULL, NULL, NULL, 'rfc4733', NULL, 'yes', 'no', NULL, NULL, NULL, NULL, NULL, 'yes', NULL, 'yes', NULL, NULL, NULL, NULL, NULL, NULL, '1002', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'no', 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', NULL, '2026-10-06 15:26:36', '2026-10-06 15:26:36', 0, NULL, NULL, 60, NULL, NULL, 1, 1, 0);
INSERT INTO `ps_endpoints` VALUES ('12200000416', 'line', 'transport-udp', '12200000416', NULL, 'inbound-dialer', 'all', 'ulaw,alaw,g729,gsm', 'no', NULL, NULL, NULL, NULL, 'rfc4733', NULL, 'yes', 'no', NULL, NULL, NULL, NULL, NULL, 'yes', NULL, 'yes', NULL, NULL, NULL, NULL, 'no', NULL, '12200000416', NULL, NULL, NULL, NULL, 'yes', 'yes', 'no', 'no', 'no', 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '8.130.121.184', '12200000416', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'agentId=109901171721000155', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', 'yes', '2026-09-16 23:30:27', '2026-09-16 23:30:27', 0, '', NULL, 60, NULL, NULL, 1, 1, 0);
INSERT INTO `ps_endpoints` VALUES ('15011071226', 'attend', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', NULL, '2026-10-06 15:25:49', '2026-10-06 15:25:49', 0, NULL, NULL, 60, '15011071226', NULL, 1, 1, 0);
INSERT INTO `ps_endpoints` VALUES ('15011111111', 'attend', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', NULL, '2026-10-07 23:56:52', '2026-10-07 23:56:52', 0, NULL, NULL, 60, '15011111111', NULL, 1, 1, 0);
INSERT INTO `ps_endpoints` VALUES ('66666666', 'line', 'transport-udp', '66666666', '2101967587846180864', 'inbound-dialer', 'all', 'ulaw,alaw,g729,gsm', 'no', NULL, NULL, NULL, NULL, 'rfc4733', NULL, 'yes', 'no', NULL, NULL, NULL, NULL, NULL, 'yes', NULL, 'yes', NULL, NULL, NULL, NULL, 'no', NULL, '66666666', NULL, NULL, NULL, NULL, 'yes', 'yes', 'no', 'no', 'no', 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '106.35.221.151', '66666666', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'agentId=123132', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', 'yes', '2026-09-21 17:31:40', '2026-09-21 17:31:40', 0, NULL, NULL, 60, NULL, NULL, 1, 1, 0);
INSERT INTO `ps_endpoints` VALUES ('88888888', 'line', 'transport-udp', '88888888', '2033110455926525952', 'inbound-dialer', 'all', 'ulaw,alaw,g729,gsm', 'no', NULL, NULL, NULL, NULL, 'rfc4733', NULL, 'yes', 'no', NULL, NULL, NULL, NULL, NULL, 'yes', NULL, 'yes', NULL, NULL, NULL, NULL, 'no', NULL, '88888888', NULL, NULL, NULL, NULL, 'yes', 'yes', 'no', 'no', 'no', 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'agentId=123132', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', 'yes', '2026-03-15 17:18:01', '2026-06-09 11:37:52', 0, '', NULL, 60, NULL, NULL, 1, 1, 0);
INSERT INTO `ps_endpoints` VALUES ('99999999', 'line', 'transport-udp', '99999999', '2033721037100830720', 'inbound-dialer', 'all', 'ulaw,alaw,g729,gsm', 'no', NULL, NULL, NULL, NULL, 'rfc4733', NULL, 'yes', 'no', NULL, NULL, NULL, NULL, NULL, 'yes', NULL, 'yes', NULL, NULL, NULL, NULL, 'no', NULL, '99999999', NULL, NULL, NULL, NULL, 'yes', 'yes', 'no', 'no', 'no', 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '106.35.221.151', '999', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'agentId=123132', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '000000', 'yes', '2026-03-17 09:44:15', '2026-07-23 14:56:40', 0, '', '[\"天津市\",\"市辖区\"]', 61, NULL, NULL, 1, 1, 0);

-- ----------------------------
-- Table structure for ps_globals
-- ----------------------------
DROP TABLE IF EXISTS `ps_globals`;
CREATE TABLE `ps_globals`  (
  `id` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `max_forwards` int(0) NULL DEFAULT NULL,
  `user_agent` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `default_outbound_endpoint` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `debug` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `endpoint_identifier_order` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `max_initial_qualify_time` int(0) NULL DEFAULT NULL,
  `default_from_user` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `keep_alive_interval` int(0) NULL DEFAULT NULL,
  `regcontext` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contact_expiration_check_interval` int(0) NULL DEFAULT NULL,
  `default_voicemail_extension` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `disable_multi_domain` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `unidentified_request_count` int(0) NULL DEFAULT NULL,
  `unidentified_request_period` int(0) NULL DEFAULT NULL,
  `unidentified_request_prune_interval` int(0) NULL DEFAULT NULL,
  `default_realm` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mwi_tps_queue_high` int(0) NULL DEFAULT NULL,
  `mwi_tps_queue_low` int(0) NULL DEFAULT NULL,
  `mwi_disable_initial_unsolicited` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `ignore_uri_user_options` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `use_callerid_contact` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_contact_status_on_update_registration` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `taskprocessor_overload_trigger` enum('none','global','pjsip_only') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `norefersub` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow_sending_180_after_183` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `all_codecs_on_empty_reinvite` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `default_auth_algorithms_uas` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `default_auth_algorithms_uac` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_globals_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ps_globals
-- ----------------------------
INSERT INTO `ps_globals` VALUES ('global', NULL, NULL, NULL, NULL, 'auth_username,ip,username', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL);

-- ----------------------------
-- Table structure for ps_inbound_publications
-- ----------------------------
DROP TABLE IF EXISTS `ps_inbound_publications`;
CREATE TABLE `ps_inbound_publications`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `endpoint` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `event_asterisk-devicestate` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `event_asterisk-mwi` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_inbound_publications_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_outbound_publishes
-- ----------------------------
DROP TABLE IF EXISTS `ps_outbound_publishes`;
CREATE TABLE `ps_outbound_publishes`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `expiration` int(0) NULL DEFAULT NULL,
  `outbound_auth` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `outbound_proxy` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `server_uri` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `from_uri` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `to_uri` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `event` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `max_auth_attempts` int(0) NULL DEFAULT NULL,
  `transport` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `multi_user` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `@body` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `@context` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `@exten` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_outbound_publishes_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_registrations
-- ----------------------------
DROP TABLE IF EXISTS `ps_registrations`;
CREATE TABLE `ps_registrations`  (
  `id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `auth_rejection_permanent` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `client_uri` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contact_user` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `expiration` int(0) NULL DEFAULT NULL,
  `max_retries` int(0) NULL DEFAULT NULL,
  `outbound_auth` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `outbound_proxy` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `retry_interval` int(0) NULL DEFAULT NULL,
  `forbidden_retry_interval` int(0) NULL DEFAULT NULL,
  `server_uri` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `transport` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `support_path` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `fatal_retry_interval` int(0) NULL DEFAULT NULL,
  `line` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `endpoint` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `support_outbound` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contact_header_params` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `max_random_initial_delay` int(0) NULL DEFAULT NULL,
  `security_negotiation` enum('no','mediasec') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `security_mechanisms` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `user_agent` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_registrations_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_resource_list
-- ----------------------------
DROP TABLE IF EXISTS `ps_resource_list`;
CREATE TABLE `ps_resource_list`  (
  `id` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `list_item` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `event` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `full_state` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `notification_batch_interval` int(0) NULL DEFAULT NULL,
  `resource_display_name` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_resource_list_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_subscription_persistence
-- ----------------------------
DROP TABLE IF EXISTS `ps_subscription_persistence`;
CREATE TABLE `ps_subscription_persistence`  (
  `id` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `packet` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `src_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `src_port` int(0) NULL DEFAULT NULL,
  `transport_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `local_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `local_port` int(0) NULL DEFAULT NULL,
  `cseq` int(0) NULL DEFAULT NULL,
  `tag` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `endpoint` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `expires` int(0) NULL DEFAULT NULL,
  `contact_uri` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `prune_on_boot` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `generator_data` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_subscription_persistence_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_systems
-- ----------------------------
DROP TABLE IF EXISTS `ps_systems`;
CREATE TABLE `ps_systems`  (
  `id` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `timer_t1` int(0) NULL DEFAULT NULL,
  `timer_b` int(0) NULL DEFAULT NULL,
  `compact_headers` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `threadpool_initial_size` int(0) NULL DEFAULT NULL,
  `threadpool_auto_increment` int(0) NULL DEFAULT NULL,
  `threadpool_idle_timeout` int(0) NULL DEFAULT NULL,
  `threadpool_max_size` int(0) NULL DEFAULT NULL,
  `disable_tcp_switch` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `follow_early_media_fork` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `accept_multiple_sdp_answers` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `disable_rport` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_systems_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ps_transports
-- ----------------------------
DROP TABLE IF EXISTS `ps_transports`;
CREATE TABLE `ps_transports`  (
  `id` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `async_operations` int(0) NULL DEFAULT NULL,
  `bind` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `ca_list_file` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `cert_file` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `cipher` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `domain` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `external_media_address` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `external_signaling_address` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `external_signaling_port` int(0) NULL DEFAULT NULL,
  `method` enum('default','unspecified','tlsv1','tlsv1_1','tlsv1_2','tlsv1_3','sslv2','sslv23','sslv3') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `local_net` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `password` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `priv_key_file` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `protocol` enum('udp','tcp','tls','ws','wss','flow') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `require_client_cert` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `verify_client` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `verify_server` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tos` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `cos` int(0) NULL DEFAULT NULL,
  `allow_reload` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `symmetric_transport` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow_wildcard_certs` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tcp_keepalive_enable` tinyint(1) NULL DEFAULT NULL,
  `tcp_keepalive_idle_time` int(0) NULL DEFAULT NULL,
  `tcp_keepalive_interval_time` int(0) NULL DEFAULT NULL,
  `tcp_keepalive_probe_count` int(0) NULL DEFAULT NULL,
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  UNIQUE INDEX `id`(`id`) USING BTREE,
  INDEX `ps_transports_id`(`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for queue_log
-- ----------------------------
DROP TABLE IF EXISTS `queue_log`;
CREATE TABLE `queue_log`  (
  `id` bigint(0) NOT NULL AUTO_INCREMENT,
  `time` datetime(0) NULL DEFAULT NULL,
  `callid` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queuename` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `agent` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `event` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `data1` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `data2` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `data3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `data4` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `data5` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `id`(`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for queue_members
-- ----------------------------
DROP TABLE IF EXISTS `queue_members`;
CREATE TABLE `queue_members`  (
  `queue_name` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `interface` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `membername` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `state_interface` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `penalty` int(0) NULL DEFAULT NULL,
  `paused` int(0) NULL DEFAULT NULL,
  `uniqueid` int(0) NOT NULL AUTO_INCREMENT,
  `wrapuptime` int(0) NULL DEFAULT NULL,
  `ringinuse` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `reason_paused` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  PRIMARY KEY (`queue_name`, `interface`) USING BTREE,
  UNIQUE INDEX `uniqueid`(`uniqueid`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 57 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of queue_members
-- ----------------------------
INSERT INTO `queue_members` VALUES ('supporttest01', 'PJSIP/1001', '1001', 'PJSIP/1001', NULL, 0, 56, NULL, 'no', NULL, NULL, 1, '2026-09-21 23:47:25', 1, '2026-10-08 23:44:12', 0);
INSERT INTO `queue_members` VALUES ('supporttest01', 'PJSIP/1002', '1002', 'PJSIP/1002', NULL, 1, 28, NULL, NULL, NULL, NULL, 1, '2026-10-06 17:28:32', 1, '2026-10-07 19:15:46', 0);
INSERT INTO `queue_members` VALUES ('supporttest01', 'PJSIP/15011071226@88888888', '15011071226', 'PJSIP/88888888', NULL, 1, 45, NULL, 'yes', NULL, NULL, 1, '2026-10-06 17:30:45', 1, '2026-10-08 23:33:29', 0);
INSERT INTO `queue_members` VALUES ('supporttest01', 'PJSIP/15011111111@88888888', '15011111111', 'PJSIP/88888888', NULL, 1, 51, NULL, 'yes', NULL, NULL, 1, '2026-10-07 23:57:04', 1, '2026-10-08 21:12:35', 0);
INSERT INTO `queue_members` VALUES ('supporttest02', 'PJSIP/15011071226@88888888', '15011071226', NULL, NULL, 0, 38, NULL, NULL, NULL, NULL, 1, '2026-10-06 17:50:02', 1, '2026-10-08 23:32:57', 0);

-- ----------------------------
-- Table structure for queue_rules
-- ----------------------------
DROP TABLE IF EXISTS `queue_rules`;
CREATE TABLE `queue_rules`  (
  `rule_name` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `time` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `min_penalty` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `max_penalty` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for queues
-- ----------------------------
DROP TABLE IF EXISTS `queues`;
CREATE TABLE `queues`  (
  `name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `show_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '中文名称',
  `musiconhold` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `announce` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `context` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `timeout` int(0) NULL DEFAULT NULL,
  `ringinuse` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `setinterfacevar` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `setqueuevar` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `setqueueentryvar` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `monitor_format` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `membermacro` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `membergosub` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_youarenext` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_thereare` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_callswaiting` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_quantity1` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_quantity2` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_holdtime` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_minutes` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_minute` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_seconds` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_thankyou` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_callerannounce` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `queue_reporthold` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `announce_frequency` int(0) NULL DEFAULT NULL,
  `announce_to_first_user` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `min_announce_frequency` int(0) NULL DEFAULT NULL,
  `announce_round_seconds` int(0) NULL DEFAULT NULL,
  `announce_holdtime` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `announce_position` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `announce_position_limit` int(0) NULL DEFAULT NULL,
  `periodic_announce` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `periodic_announce_frequency` int(0) NULL DEFAULT NULL,
  `relative_periodic_announce` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `random_periodic_announce` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `retry` int(0) NULL DEFAULT NULL,
  `wrapuptime` int(0) NULL DEFAULT NULL,
  `penaltymemberslimit` int(0) NULL DEFAULT NULL,
  `autofill` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `monitor_type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `autopause` enum('yes','no','all') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `autopausedelay` int(0) NULL DEFAULT NULL,
  `autopausebusy` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `autopauseunavail` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `maxlen` int(0) NULL DEFAULT NULL,
  `servicelevel` int(0) NULL DEFAULT NULL,
  `strategy` enum('ringall','leastrecent','fewestcalls','random','rrmemory','linear','wrandom','rrordered') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `joinempty` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `leavewhenempty` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `reportholdtime` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `memberdelay` int(0) NULL DEFAULT NULL,
  `weight` int(0) NULL DEFAULT NULL,
  `timeoutrestart` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `defaultrule` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `timeoutpriority` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `log_restricted_caller_id` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) COMMENT '创建时间',
  `update_time` datetime(0) NOT NULL DEFAULT CURRENT_TIMESTAMP(0) ON UPDATE CURRENT_TIMESTAMP(0) COMMENT '更新时间',
  `create_org` bigint(0) NULL DEFAULT NULL COMMENT '创建部门',
  `create_user` bigint(0) NOT NULL DEFAULT 1 COMMENT '创建人',
  `update_user` int(0) NOT NULL DEFAULT 1 COMMENT '更新人',
  `delete_time` bigint(0) NOT NULL DEFAULT 0 COMMENT '删除时间',
  `tenant_code` varchar(6) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT '000000' COMMENT '所属租户',
  PRIMARY KEY (`name`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of queues
-- ----------------------------
INSERT INTO `queues` VALUES ('supporttest01', '测试1', NULL, NULL, 'default', 10, 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, -1, 0, NULL, 'yes', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'rrmemory', NULL, NULL, NULL, NULL, NULL, 'no', NULL, NULL, NULL, '2026-01-27 09:18:49', '2026-05-26 15:46:36', NULL, 1, 1, 0, '000000');
INSERT INTO `queues` VALUES ('supporttest02', '测试2', NULL, NULL, NULL, 10, 'no', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, -1, 0, NULL, 'yes', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'rrmemory', NULL, NULL, NULL, NULL, NULL, 'no', NULL, NULL, NULL, '2026-01-27 09:18:49', '2026-10-06 17:49:26', NULL, 1, 1, 0, '000000');

-- ----------------------------
-- Table structure for sippeers
-- ----------------------------
DROP TABLE IF EXISTS `sippeers`;
CREATE TABLE `sippeers`  (
  `id` int(0) NOT NULL AUTO_INCREMENT,
  `name` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `ipaddr` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `port` int(0) NULL DEFAULT NULL,
  `regseconds` int(0) NULL DEFAULT NULL,
  `defaultuser` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `fullcontact` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `regserver` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `useragent` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `lastms` int(0) NULL DEFAULT NULL,
  `host` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `type` enum('friend','user','peer') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `context` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `permit` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `deny` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `secret` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `md5secret` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `remotesecret` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `transport` enum('udp','tcp','tls','ws','wss','udp,tcp','tcp,udp') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dtmfmode` enum('rfc2833','info','shortinfo','inband','auto') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `directmedia` enum('yes','no','nonat','update','outgoing') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `nat` varchar(29) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callgroup` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `pickupgroup` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `language` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `disallow` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allow` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `insecure` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `trustrpid` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `progressinband` enum('yes','no','never') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `promiscredir` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `useclientcode` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `accountcode` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `setvar` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callerid` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `amaflags` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callcounter` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `busylevel` int(0) NULL DEFAULT NULL,
  `allowoverlap` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allowsubscribe` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `videosupport` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `maxcallbitrate` int(0) NULL DEFAULT NULL,
  `rfc2833compensate` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailbox` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `session-timers` enum('accept','refuse','originate') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `session-expires` int(0) NULL DEFAULT NULL,
  `session-minse` int(0) NULL DEFAULT NULL,
  `session-refresher` enum('uac','uas') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `t38pt_usertpsource` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `regexten` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `fromdomain` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `fromuser` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `qualify` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `defaultip` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rtptimeout` int(0) NULL DEFAULT NULL,
  `rtpholdtimeout` int(0) NULL DEFAULT NULL,
  `sendrpid` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `outboundproxy` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callbackextension` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `timert1` int(0) NULL DEFAULT NULL,
  `timerb` int(0) NULL DEFAULT NULL,
  `qualifyfreq` int(0) NULL DEFAULT NULL,
  `constantssrc` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contactpermit` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `contactdeny` varchar(95) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `usereqphone` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `textsupport` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `faxdetect` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `buggymwi` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `auth` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `fullname` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `trunkname` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `cid_number` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callingpres` enum('allowed_not_screened','allowed_passed_screen','allowed_failed_screen','allowed','prohib_not_screened','prohib_passed_screen','prohib_failed_screen','prohib') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mohinterpret` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mohsuggest` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `parkinglot` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `hasvoicemail` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `subscribemwi` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `vmexten` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `autoframing` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `rtpkeepalive` int(0) NULL DEFAULT NULL,
  `call-limit` int(0) NULL DEFAULT NULL,
  `g726nonstandard` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `ignoresdpversion` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `allowtransfer` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dynamic` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `path` varchar(256) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `supportpath` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `name`(`name`) USING BTREE,
  INDEX `sippeers_name`(`name`) USING BTREE,
  INDEX `sippeers_name_host`(`name`, `host`) USING BTREE,
  INDEX `sippeers_ipaddr_port`(`ipaddr`, `port`) USING BTREE,
  INDEX `sippeers_host_port`(`host`, `port`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for stir_tn
-- ----------------------------
DROP TABLE IF EXISTS `stir_tn`;
CREATE TABLE `stir_tn`  (
  `id` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `private_key_file` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `public_cert_url` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `attest_level` varchar(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `send_mky` enum('0','1','off','on','false','true','no','yes') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for voicemail
-- ----------------------------
DROP TABLE IF EXISTS `voicemail`;
CREATE TABLE `voicemail`  (
  `uniqueid` int(0) NOT NULL AUTO_INCREMENT,
  `context` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `mailbox` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `password` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `fullname` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `alias` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `email` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `pager` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `attach` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `attachfmt` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `serveremail` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `language` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tz` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `deletevoicemail` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `saycid` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sendvoicemail` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `review` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `tempgreetwarn` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `operator` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `envelope` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `sayduration` int(0) NULL DEFAULT NULL,
  `forcename` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `forcegreetings` enum('yes','no') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callback` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `dialout` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `exitcontext` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `maxmsg` int(0) NULL DEFAULT NULL,
  `volgain` decimal(5, 2) NULL DEFAULT NULL,
  `imapuser` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `imappassword` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `imapserver` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `imapport` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `imapflags` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `stamp` datetime(0) NULL DEFAULT NULL,
  PRIMARY KEY (`uniqueid`) USING BTREE,
  INDEX `voicemail_mailbox`(`mailbox`) USING BTREE,
  INDEX `voicemail_context`(`context`) USING BTREE,
  INDEX `voicemail_mailbox_context`(`mailbox`, `context`) USING BTREE,
  INDEX `voicemail_imapuser`(`imapuser`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for voicemail_messages
-- ----------------------------
DROP TABLE IF EXISTS `voicemail_messages`;
CREATE TABLE `voicemail_messages`  (
  `dir` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `msgnum` int(0) NOT NULL,
  `context` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `callerid` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `origtime` int(0) NULL DEFAULT NULL,
  `duration` int(0) NULL DEFAULT NULL,
  `recording` longblob NULL,
  `flag` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `category` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailboxuser` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `mailboxcontext` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `msg_id` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  PRIMARY KEY (`dir`, `msgnum`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

SET FOREIGN_KEY_CHECKS = 1;
