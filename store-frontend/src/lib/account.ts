export type Contact = {
  name: string;
  phone: string;
  country: string | null;
  address: string | null;
};

export type Profile = Contact & { id: string; mail: string; role: 'USER' | 'ADMIN' };

export function destination(value: string | null) {
  if (value === '/checkout?method=PICKUP') return value;
  return value && /^\/(?:account|checkout|orders\/[\w-]{1,100}|admin(?:\/(?:products|orders)(?:\/[\w-]{1,100})?)?)$/.test(value)
    ? value : '/account';
}

export function field(form: FormData, key: string) {
  const value = form.get(key);
  return typeof value === 'string' ? value.trim() : '';
}

export function contactFields(form: FormData, pickup = false): Contact {
  return {
    name: field(form, 'name'), phone: field(form, 'phone'),
    country: pickup ? null : field(form, 'country') || null,
    address: pickup ? null : field(form, 'address') || null
  };
}

export function contactError(contact: Contact, requireAddress = false) {
  const { name, phone, country, address } = contact;
  if (!name || name.length > 120) return 'Enter a name up to 120 characters.';
  if (phone.length > 30 || (!/^[0-9]{10}$/.test(phone)
      && !(/^\+[1-9][0-9]*(?:[ -][0-9]+)*$/.test(phone) && /^\+[1-9][0-9]{7,14}$/.test(phone.replace(/[ -]/g, ''))))) {
    return 'Use 10 local digits or an international number starting with + and 8 to 15 digits.';
  }
  if ((requireAddress || address || country) && (!address || !country || address.length > 500)) {
    return 'Enter both the country and a full delivery address up to 500 characters.';
  }
}
