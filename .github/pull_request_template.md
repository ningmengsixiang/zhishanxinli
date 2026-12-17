## 提交说明

- spec_version：
- 关联任务（TK / 原 T-）：
- 覆盖的 REQ / SC：
- 关联 TC / INV：

## 验证证据

- [ ] `python3 docs/verify_docs.py` 通过（退出码：）
- [ ] `python3 docs/verify_selfdev.py` 通过
- [ ] `python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage draft --version <当前版本>` 通过
- 命令、退出码、通过计数：
- EVD 路径（`docs/99-assets/evidence/EVD-xxx`）：

## 影响与回滚

- 影响面（模块 / 数据 / 接口 / UI）：
- 回滚方案：
- 未决 CLAR / 风险 / 豁免：

## 门禁自检

- [ ] 未编造证据，未删除失败用例、未放宽断言
- [ ] 未绕过人工门禁（范围 / 生产数据 / 资金规则 / 合规 / 发布 / 标准偏差）
- [ ] 默认只开 PR，不自动合并