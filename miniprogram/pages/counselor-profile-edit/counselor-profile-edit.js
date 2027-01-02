const { get, patch, upload, showError } = require('../../utils/request');
const C = require('../../utils/counselor');

const TITLES = {
  QUALIFICATION: '资质证书', SPECIALTY: '擅长领域', EDUCATION: '教育经历', HONOR: '荣誉',
  TRAINING: '培训经历', CONSULTING_EXPERIENCE: '咨询经历', SUPERVISION: '督导经历',
  WORK_EXPERIENCE: '工作经历', PERSONAL_EXPERIENCE: '个人体验', PATENT: '专利著作经历',
  PRACTICE_INTRO: '执业档案', PRACTICE_BASIC: '基本信息', PRACTICE_TITLES: '个人头衔'
};

const GENDER_OPTS = [{ value: 'MALE', label: '男' }, { value: 'FEMALE', label: '女' }, { value: 'UNKNOWN', label: '保密' }];
const TRAINING_FORM_OPTS = [{ value: 'ONLINE', label: '线上' }, { value: 'OFFLINE', label: '线下' }];
const TERM_OPTS = [{ value: '', label: '不设置' }, { value: 'LONG_TERM', label: '长程' }, { value: 'SHORT_TERM', label: '短程' }];
const CONSULT_OPTS = [{ value: 'INDIVIDUAL', label: '个体咨询' }, { value: 'GROUP', label: '团体咨询' }, { value: 'FAMILY', label: '家庭咨询' }];
const SUPERVISION_OPTS = [{ value: 'INDIVIDUAL', label: '个体督导' }, { value: 'GROUP', label: '团体督导' }];
const DEGREE_OPTS = ['博士', '硕士', '本科', '大专', '中专/高中', '其他'].map((v) => ({ value: v, label: v }));
const STUDY_FORM_OPTS = ['全日制', '非全日制', '其他'].map((v) => ({ value: v, label: v }));
const MARRIAGE_OPTS = [{ value: '', label: '不设置' }, { value: '未婚', label: '未婚' }, { value: '已婚', label: '已婚' }, { value: '离异', label: '离异' }, { value: '丧偶', label: '丧偶' }, { value: '其他', label: '其他' }];
const VENUE_OPTS = [{ value: '', label: '不设置' }, { value: '线上', label: '线上' }, { value: '线下', label: '线下' }, { value: '均可', label: '线上线下均可' }];
const AGE_OPTS = [
  { value: '', label: '不设置' }, { value: 'BELOW_18', label: '18岁以下' }, { value: 'AGE_18_25', label: '18-25岁' },
  { value: 'AGE_26_35', label: '26-35岁' }, { value: 'AGE_36_45', label: '36-45岁' }, { value: 'AGE_46_55', label: '46-55岁' }, { value: 'ABOVE_55', label: '55岁以上' }
];

function req(key, label, extra) { return Object.assign({ key, label, type: 'text', required: true }, extra || {}); }
function opt(key, label, extra) { return Object.assign({ key, label, type: 'text', required: false }, extra || {}); }
function picker(key, label, options, required, placeholder) {
  return { key, label, type: 'picker', options, required: !!required, placeholder: placeholder || '请选择' };
}
function area(key, label, max, required) { return { key, label, type: 'textarea', maxlength: max, required: !!required }; }
function evidence(min, max) { return { key: 'images', label: '证明材料', type: 'images', minCount: min, maxCount: max || 9, required: min > 0 }; }
function tagsField(key, label, required, maxLen, maxCount) {
  return { key, label, type: 'tags', required: !!required, maxLen, maxCount, placeholder: '多个用逗号分隔，如：情绪压力，人际关系' };
}

const SCHEMAS = {
  QUALIFICATION: [req('name', '资质名称', { maxlength: 50 }), req('certNo', '资质编号', { maxlength: 64 }), req('issuedAt', '发证时间', { maxlength: 20, placeholder: '如 2021-06' }), req('issuer', '发证机构', { maxlength: 60 }), evidence(1, 9)],
  SPECIALTY: [tagsField('specialties', '擅长方向', true, 20, 12), tagsField('audience', '擅长群体', false, 30, 30), tagsField('styles', '咨询风格', false, 30, 30), tagsField('services', '擅长服务', false, 30, 30), tagsField('schools', '咨询流派', false, 30, 30), tagsField('languages', '语言能力', false, 30, 30)],
  EDUCATION: [req('school', '毕业院校', { maxlength: 60 }), picker('degree', '学历', DEGREE_OPTS, true), picker('studyForm', '学历形式', STUDY_FORM_OPTS, true), req('major', '所学专业', { maxlength: 60 }), req('startAt', '开始时间', { maxlength: 20, placeholder: '如 2014.09' }), req('endAt', '结束时间', { maxlength: 20, placeholder: '如 2018.06' }), req('certNo', '证书编号', { maxlength: 64 }), evidence(0, 9)],
  HONOR: [req('name', '荣誉名称', { maxlength: 60 }), req('issuer', '颁发机构', { maxlength: 60 }), req('issuedAt', '发证时间', { maxlength: 20, placeholder: '如 2021-12' }), evidence(1, 9)],
  TRAINING: [req('organizer', '主办机构', { maxlength: 60 }), req('name', '培训名称', { maxlength: 80 }), picker('form', '培训形式', TRAINING_FORM_OPTS, true), req('startAt', '开始时间', { maxlength: 20 }), req('endAt', '结束时间', { maxlength: 20 }), req('hours', '培训时长（小时）', { maxlength: 10, inputType: 'digit' }), picker('termType', '长程/短程', TERM_OPTS, false), req('teacher', '培训老师', { maxlength: 50 }), evidence(1, 9)],
  CONSULTING_EXPERIENCE: [picker('consultType', '咨询类型', CONSULT_OPTS, true), req('startAt', '开始时间', { maxlength: 20 }), req('endAt', '结束时间', { maxlength: 20 }), req('hours', '咨询时长（小时）', { maxlength: 10, inputType: 'digit' }), req('address', '咨询地址', { maxlength: 120 }), req('witness', '证明人', { maxlength: 30 }), req('witnessPhone', '证明人电话', { maxlength: 20 }), evidence(1, 9)],
  SUPERVISION: [picker('supervisionType', '督导类型', SUPERVISION_OPTS, true), req('startAt', '开始时间', { maxlength: 20 }), req('endAt', '结束时间', { maxlength: 20 }), req('hours', '督导时长（小时）', { maxlength: 10, inputType: 'digit' }), req('supervisor', '督导师', { maxlength: 30 }), req('supervisorQualification', '督导师资质', { maxlength: 50 }), req('supervisorNo', '督导师编号', { maxlength: 50 }), evidence(1, 9)],
  WORK_EXPERIENCE: [req('position', '职位名称', { maxlength: 50 }), req('nature', '工作性质', { maxlength: 30 }), req('status', '工作状态', { maxlength: 30 }), req('organization', '所在机构', { maxlength: 80 }), req('department', '所在科室', { maxlength: 50 }), area('content', '工作内容', 500, true), req('startAt', '开始时间', { maxlength: 20 }), req('endAt', '结束时间', { maxlength: 20 }), evidence(0, 9)],
  PERSONAL_EXPERIENCE: [area('content', '体验内容', 300, true), req('startAt', '开始时间', { maxlength: 20 }), req('endAt', '结束时间', { maxlength: 20 }), req('hours', '体验时长（小时）', { maxlength: 10, inputType: 'digit' }), req('leader', '带领者', { maxlength: 30 }), req('leaderQualification', '带领者资质', { maxlength: 50 }), req('leaderOrientation', '带领者取向', { maxlength: 50 }), evidence(1, 9)],
  PATENT: [req('type', '类型', { maxlength: 30, placeholder: '如 专利 / 著作' }), area('description', '描述', 500, true), evidence(1, 9)],
  PRACTICE_INTRO: [
    { key: 'avatar', label: '头像', type: 'images', minCount: 0, maxCount: 1, required: false },
    area('intro', '个人介绍', 500, false),
    area('message', '咨询师寄语', 500, false),
    picker('venueType', '咨询场地类型', VENUE_OPTS, false),
    opt('venueRegion', '所在地区', { maxlength: 50 }),
    opt('venueAddress', '详细地址', { maxlength: 200 })
  ],
  PRACTICE_BASIC: [
    req('realName', '姓名', { maxlength: 30 }),
    picker('gender', '性别', GENDER_OPTS, true),
    opt('birthday', '生日', { maxlength: 10, placeholder: '如 1990-05-01' }),
    picker('maritalStatus', '婚姻状况', MARRIAGE_OPTS, false),
    opt('ethnicity', '民族', { maxlength: 20 }),
    opt('wechat', '微信号', { maxlength: 50 }),
    opt('email', '邮箱', { maxlength: 100 }),
    opt('location', '所在地', { maxlength: 60 }),
    picker('education', '学历', [{ value: '', label: '不设置' }].concat(DEGREE_OPTS), false),
    opt('yearsExp', '从业年限', { maxlength: 20, placeholder: '如 5年' }),
    picker('ageRange', '年龄段', AGE_OPTS, false)
  ],
  PRACTICE_TITLES: [{ key: 'titles', label: '个人头衔', type: 'tags', required: true, maxLen: 20, maxCount: 3, placeholder: '最多 3 个，用逗号分隔，如：国家二级心理咨询师' }]
};

function initialField(f) {
  const base = Object.assign({}, f, { value: '', valueLabel: '', pickerIndex: 0, images: [], uploading: false });
  if (f.type === 'picker') {
    const first = f.options[0];
    base.value = first ? first.value : '';
    base.valueLabel = first ? first.label : '';
    base.pickerIndex = 0;
  }
  return base;
}

function hydrateField(f, payload) {
  const out = initialField(f);
  const raw = payload ? payload[f.key] : undefined;
  if (f.type === 'picker') {
    if (raw !== undefined && raw !== null && raw !== '') {
      let idx = f.options.findIndex((o) => o.value === raw);
      if (idx < 0) idx = f.options.findIndex((o) => o.label === raw);
      if (idx >= 0) {
        out.pickerIndex = idx;
        out.value = f.options[idx].value;
        out.valueLabel = f.options[idx].label;
      }
    }
  } else if (f.type === 'tags') {
    out.value = Array.isArray(raw) ? raw.join('，') : (raw ? String(raw) : '');
  } else if (f.type === 'images') {
    if (Array.isArray(raw)) out.images = raw.slice();
    else if (typeof raw === 'string' && raw) out.images = [raw];
  } else if (raw !== undefined && raw !== null) {
    out.value = String(raw);
  }
  return out;
}

function splitTags(text) {
  return String(text || '').split(/[,，、\/]/).map((s) => s.trim()).filter(Boolean);
}

Page({
  data: {
    statusBarHeight: 20,
    loading: true,
    error: '',
    submitting: false,
    category: '',
    title: '',
    itemId: '',
    audited: false,
    fields: []
  },

  onLoad(options) {
    const category = options.category || '';
    const schema = SCHEMAS[category] || [];
    this.setData({
      statusBarHeight: C.statusBarHeight(),
      category,
      itemId: options.id || '',
      title: TITLES[category] || '编辑',
      audited: !['SPECIALTY', 'PRACTICE_INTRO'].includes(category),
      fields: schema.map(initialField)
    });
    this.loadExisting();
  },

  async loadExisting() {
    this.setData({ loading: true, error: '' });
    try {
      const d = await get('/api/v1/app/counselor/profile', { category: this.data.category });
      const section = (d.sections || {})[this.data.category] || {};
      const items = section.items || [];
      let item = null;
      if (this.data.itemId) item = items.find((it) => String(it.id) === String(this.data.itemId)) || null;
      else if (section.single) item = items[0] || null;
      const payload = item ? (item.payload || {}) : {};
      const schema = SCHEMAS[this.data.category] || [];
      const fields = schema.map((f) => hydrateField(f, payload));
      this.setData({ loading: false, fields, existingStatus: item ? item.status : '', existingId: item ? item.id : '' });
    } catch (e) {
      this.setData({ loading: false, error: e.message || '加载失败' });
    }
  },

  onBack() { C.goBack('/pages/counselor-profile-info/counselor-profile-info'); },

  onInput(e) {
    const idx = Number(e.currentTarget.dataset.index);
    this.setData({ [`fields[${idx}].value`]: e.detail.value || '' });
  },

  onPickerChange(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const field = this.data.fields[idx];
    const optIdx = Number(e.detail.value || 0);
    const chosen = field.options[optIdx] || field.options[0];
    this.setData({
      [`fields[${idx}].pickerIndex`]: optIdx,
      [`fields[${idx}].value`]: chosen.value,
      [`fields[${idx}].valueLabel`]: chosen.label
    });
  },

  onChooseImages(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const field = this.data.fields[idx];
    if (field.uploading) return;
    const remain = (field.maxCount || 9) - field.images.length;
    if (remain <= 0) return;
    wx.chooseMedia({
      count: remain,
      mediaType: ['image'],
      sizeType: ['compressed'],
      sourceType: ['album', 'camera'],
      success: async (res) => {
        const files = (res.tempFiles || []).map((f) => f.tempFilePath).filter(Boolean);
        if (!files.length) return;
        this.setData({ [`fields[${idx}].uploading`]: true });
        try {
          const urls = [];
          for (let i = 0; i < files.length; i++) {
            const out = await upload('/api/v1/app/files', files[i]);
            if (out && out.url) urls.push(out.url);
          }
          const merged = this.data.fields[idx].images.concat(urls).slice(0, field.maxCount || 9);
          this.setData({ [`fields[${idx}].images`]: merged, [`fields[${idx}].uploading`]: false });
        } catch (err) {
          this.setData({ [`fields[${idx}].uploading`]: false });
          showError(err, '图片上传失败');
        }
      }
    });
  },

  onRemoveImage(e) {
    const idx = Number(e.currentTarget.dataset.index);
    const imgIdx = Number(e.currentTarget.dataset.img);
    const images = this.data.fields[idx].images.slice();
    images.splice(imgIdx, 1);
    this.setData({ [`fields[${idx}].images`]: images });
  },

  buildPayload() {
    const fields = this.data.fields;
    const payload = {};
    for (let i = 0; i < fields.length; i++) {
      const f = fields[i];
      if (f.type === 'images') {
        const images = f.images || [];
        if (f.minCount > 0 && images.length < f.minCount) {
          return { error: `请上传${f.label}至少 ${f.minCount} 张` };
        }
        if (f.key === 'avatar') {
          if (images.length) payload.avatar = images[0];
        } else {
          payload.images = images;
        }
      } else if (f.type === 'tags') {
        const arr = splitTags(f.value);
        if (f.required && !arr.length) return { error: `请填写${f.label}` };
        if (arr.length > f.maxCount) return { error: `${f.label}最多 ${f.maxCount} 个` };
        for (let j = 0; j < arr.length; j++) {
          if (arr[j].length > f.maxLen) return { error: `${f.label}单个标签不能超过 ${f.maxLen} 字` };
        }
        if (arr.length) payload[f.key] = arr;
        else if (f.required) payload[f.key] = [];
      } else if (f.type === 'picker') {
        const val = f.value;
        if (f.required && (val === '' || val === null || val === undefined)) return { error: `请选择${f.label}` };
        if (val !== '' && val !== null && val !== undefined) payload[f.key] = val;
      } else {
        const val = String(f.value || '').trim();
        if (f.required && !val) return { error: `请填写${f.label}` };
        if (val && f.maxlength && val.length > f.maxlength) return { error: `${f.label}不能超过 ${f.maxlength} 字` };
        if (val) payload[f.key] = val;
      }
    }
    if (['TRAINING', 'CONSULTING_EXPERIENCE', 'SUPERVISION', 'PERSONAL_EXPERIENCE'].includes(this.data.category)) {
      const hours = Number(payload.hours);
      if (!(hours > 0 && hours <= 100000)) return { error: '时长需为大于 0 的数字' };
      payload.hours = hours;
    }
    return { payload };
  },

  async onSubmit() {
    if (this.data.submitting) return;
    const built = this.buildPayload();
    if (built.error) { wx.showToast({ title: built.error, icon: 'none' }); return; }
    const body = { category: this.data.category, payload: built.payload };
    const isSingle = SCHEMAS[this.data.category] && ['SPECIALTY', 'PRACTICE_INTRO', 'PRACTICE_BASIC', 'PRACTICE_TITLES'].includes(this.data.category);
    if (!isSingle && this.data.existingId) body.id = this.data.existingId;
    this.setData({ submitting: true });
    try {
      await patch('/api/v1/app/counselor/profile', body);
      this.setData({ submitting: false });
      const pending = this.data.audited && this.data.category !== 'PRACTICE_INTRO';
      wx.showToast({ title: pending ? '已提交审核' : '已保存', icon: 'success' });
      setTimeout(() => C.goBack('/pages/counselor-profile-info/counselor-profile-info'), 600);
    } catch (e) {
      this.setData({ submitting: false });
      showError(e);
    }
  }
});
