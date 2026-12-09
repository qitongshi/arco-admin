/**
 * 系统登录页（Arco Pro 风格：品牌介绍 + 表单双栏）。
 * 只采集账号与密码；权限、履职身份与菜单一律在登录后由服务端会话态下发。
 */
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Button, Checkbox, Form, Input, Message } from '@arco-design/web-react';
import { IconUser, IconLock, IconSafe, IconMenu, IconFile } from '@arco-design/web-react/icon';
import ArcoLogo from '@/components/ArcoLogo';
import { useSessionStore } from '@/store/sessionStore';

interface LoginValues {
  account: string;
  rawPassword: string;
}

const DEMO_ACCOUNT = 'sys_admin';
const DEMO_PASSWORD = 'Admin@123456';
const REMEMBER_KEY = 'admin_login_account';

const FEATURES = [
  { icon: <IconSafe />, title: '统一身份', desc: '账号与凭证集中管理' },
  { icon: <IconMenu />, title: '细粒度权限', desc: '菜单、按钮、接口分级授权' },
  { icon: <IconFile />, title: '全程留痕', desc: '登录与操作记录可追溯' },
];

export default function Login({ onSuccess, expired = false }: {
  onSuccess: () => void;
  expired?: boolean;
}) {
  const [form] = Form.useForm<LoginValues>();
  const navigate = useNavigate();
  const login = useSessionStore((s) => s.login);
  const [submitting, setSubmitting] = useState(false);
  const [remember, setRemember] = useState(true);

  const submit = async (values: LoginValues) => {
    setSubmitting(true);
    try {
      const account = values.account.trim();
      await login(account, values.rawPassword);
      if (remember) localStorage.setItem(REMEMBER_KEY, account);
      else localStorage.removeItem(REMEMBER_KEY);
      Message.success('登录成功');
      onSuccess();
      navigate('/dashboard', { replace: true });
    } catch (error) {
      const err = error as { message?: string };
      Message.error(err?.message || '登录失败，请检查账号与密码');
    } finally {
      setSubmitting(false);
    }
  };

  const fillDemo = () => {
    form.setFields({
      account: { value: DEMO_ACCOUNT },
      rawPassword: { value: DEMO_PASSWORD },
    });
  };

  return (
    <div className="login-page">
      <section className="login-brand" aria-hidden="true">
        <div className="login-brand-top">
          <ArcoLogo size={36} title="通用后台管理" titleColor="#fff" />
        </div>
        <div className="login-brand-main">
          <h1>让管理更简单</h1>
          <p>把身份、权限、组织与审计收敛到一套底座，把精力留给业务本身。</p>
          <div className="login-features">
            {FEATURES.map((f) => (
              <div className="login-feature" key={f.title}>
                <span className="login-feature-icon">{f.icon}</span>
                <span>
                  <strong>{f.title}</strong>
                  <small>{f.desc}</small>
                </span>
              </div>
            ))}
          </div>
        </div>
        <div className="login-brand-footer">通用后台管理系统 · 稳定、清晰、可追溯</div>
      </section>

      <section className="login-panel">
        <div className="login-card">
          <div className="login-card-head">
            <ArcoLogo size={34} title="" />
            <h2>登录工作台</h2>
            <p>{expired ? '会话已结束，请重新登录' : '使用账号密码进入系统'}</p>
          </div>

          <Form
            form={form}
            layout="vertical"
            initialValues={{ account: localStorage.getItem(REMEMBER_KEY) ?? '', rawPassword: '' }}
            onSubmit={submit}
            className="login-form"
          >
            <Form.Item label="账号" field="account" rules={[{ required: true, message: '请输入账号' }]}>
              <Input
                size="large"
                allowClear
                prefix={<IconUser />}
                placeholder="用户名、邮箱或手机号"
                autoComplete="username"
              />
            </Form.Item>
            <Form.Item
              label="密码"
              field="rawPassword"
              rules={[{ required: true, message: '请输入密码' }]}
            >
              <Input.Password
                size="large"
                prefix={<IconLock />}
                placeholder="请输入密码"
                autoComplete="current-password"
              />
            </Form.Item>
            <div className="login-form-row">
              <Checkbox checked={remember} onChange={setRemember}>记住账号</Checkbox>
              <button type="button" className="login-link" onClick={fillDemo}>
                填入演示账号
              </button>
            </div>
            <Button
              type="primary"
              htmlType="submit"
              size="large"
              long
              loading={submitting}
              className="login-submit"
            >
              登录
            </Button>
          </Form>

          <div className="login-hint">
            演示账号 <code>{DEMO_ACCOUNT}</code> / <code>{DEMO_PASSWORD}</code>
            <br />
            正式账号由管理员统一分配。
          </div>
        </div>
      </section>
    </div>
  );
}
