-- M11-TK056 意见反馈与关于我们：复用 complaint_ticket 工单表，补充反馈联系人字段
-- 口径：PRD 5.16（投诉及意见反馈：反馈内容、图片可选、姓名、联系方式）；PRD 6.7（用户端意见反馈可在管理端工单处理并查看进度）
-- 说明：API-001（1.0.0 冻结）无意见反馈 / 关于我们 op，DATA-001 无反馈表；本迁移为运行期补充，差异见 DCF-030。

ALTER TABLE `complaint_ticket`
  ADD COLUMN `contact_name` VARCHAR(64) NULL AFTER `attachments`,
  ADD COLUMN `contact_contact` VARCHAR(128) NULL AFTER `contact_name`;