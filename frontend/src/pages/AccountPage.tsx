import { AccountSettings } from '../components/AccountSettings';

/** Bahçıvan ve yönetici panellerindeki "Hesabım" sayfası: ad ve şifre. Konum yalnızca bitki bakımına ait olduğu için burada yoktur. */
export function AccountPage() {
  return (
    <div className="page page-narrow" data-testid="account-page">
      <h1>Hesabım</h1>
      <AccountSettings />
    </div>
  );
}
