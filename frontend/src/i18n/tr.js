// All Turkish screen texts (NFR-9). Code and API stay in English; only the UI is Turkish.

export const tr = {
  appName: 'MaintainFlow',
  appTagline: 'Ekipman Bakım ve İş Emri Yönetimi',

  common: {
    save: 'Kaydet',
    cancel: 'Vazgeç',
    confirm: 'Onayla',
    edit: 'Düzenle',
    close: 'Kapat',
    loading: 'Yükleniyor...',
    yes: 'Evet',
    no: 'Hayır',
    actions: 'İşlemler',
  },

  login: {
    title: 'Giriş yap',
    username: 'Kullanıcı adı',
    password: 'Şifre',
    submit: 'Giriş yap',
    submitting: 'Giriş yapılıyor...',
    invalidCredentials: 'Kullanıcı adı veya şifre hatalı.',
  },

  layout: {
    logout: 'Çıkış yap',
    menu: 'Menü',
  },

  menu: {
    home: 'Ana sayfa',
    equipment: 'Ekipmanlar',
    reportFault: 'Arıza bildir',
    myReports: 'Raporlarım',
    reviewQueue: 'İnceleme kuyruğu',
    myWorkOrders: 'İşlerim',
    postponed: 'Ertelenen bakımlar',
    notifications: 'Bildirimler',
    users: 'Kullanıcılar',
  },

  home: {
    welcome: 'Hoş geldiniz',
    intro: 'Aşağıdaki kısayollardan veya menüden ilgili sayfaya geçebilirsiniz.',
  },

  comingSoon: {
    text: 'Bu sayfa geliştirme aşamasındadır.',
  },

  forbidden: {
    title: 'Erişim yetkiniz yok',
    text: 'Bu sayfayı görüntülemek için yetkiniz bulunmuyor.',
  },

  notFound: {
    title: 'Sayfa bulunamadı',
    back: 'Ana sayfaya dön',
  },

  users: {
    title: 'Kullanıcı yönetimi',
    add: 'Yeni kullanıcı',
    editTitle: 'Kullanıcıyı düzenle',
    createTitle: 'Yeni kullanıcı',
    fullName: 'Ad soyad',
    username: 'Kullanıcı adı',
    password: 'Şifre',
    role: 'Rol',
    specialty: 'Uzmanlık',
    status: 'Durum',
    active: 'Aktif',
    inactive: 'Pasif',
    deactivate: 'Pasife al',
    resetPassword: 'Şifre belirle',
    passwordTitle: 'Şifre belirle',
    newPassword: 'Yeni şifre',
    passwordHint: 'En az 8 karakter.',
    usernameHint: 'Harf, rakam, nokta, alt çizgi ve tire kullanılabilir.',
    deactivateConfirm: (name) =>
      `${name} pasife alınsın mı? Kullanıcı artık giriş yapamaz, kayıtları silinmez.`,
    created: 'Kullanıcı oluşturuldu.',
    updated: 'Kullanıcı güncellendi.',
    deactivated: 'Kullanıcı pasife alındı.',
    passwordChanged: 'Şifre güncellendi.',
    empty: 'Henüz kullanıcı yok.',
    search: 'Ad veya kullanıcı adı ara',
    allRoles: 'Tüm roller',
    you: '(siz)',
  },

  roles: {
    OPERATOR: 'Operatör',
    TECHNICIAN: 'Teknisyen',
    SUPERVISOR: 'Bakım sorumlusu',
  },

  specialties: {
    MECHANICAL: 'Mekanik',
    ELECTRICAL: 'Elektrik',
  },

  // API error codes (SDD Section 2.7) mapped to Turkish messages.
  errors: {
    VALIDATION_ERROR: 'Lütfen girdiğiniz bilgileri kontrol edin.',
    INVALID_FILE: 'Dosya JPEG veya PNG olmalı ve 5 MB’ı geçmemelidir.',
    UNAUTHORIZED: 'Oturumunuz sona erdi. Lütfen tekrar giriş yapın.',
    FORBIDDEN: 'Bu işlem için yetkiniz yok.',
    NOT_FOUND: 'Kayıt bulunamadı.',
    INVALID_TRANSITION: 'Bu işlem iş emrinin mevcut durumunda yapılamaz.',
    CONCURRENT_MODIFICATION: 'Kayıt başka biri tarafından değiştirildi, lütfen sayfayı yenileyin.',
    PM_CONFLICT: 'Teknisyenin devam eden bir planlı bakımı var. Onaylarsanız bakım bekletmeye alınır.',
    INTERNAL_ERROR: 'Beklenmeyen bir hata oluştu. Lütfen tekrar deneyin.',
    NETWORK: 'Sunucuya ulaşılamıyor. Bağlantınızı kontrol edin.',
  },

  // Field validation rules returned in fieldErrors[].code, mapped to Turkish messages.
  fieldErrors: {
    NotBlank: 'Bu alan zorunludur.',
    NotNull: 'Bu alan zorunludur.',
    Size: 'Uzunluk uygun değil.',
    Pattern: 'Geçersiz karakter içeriyor.',
    Duplicate: 'Bu değer zaten kullanılıyor.',
    OwnRole: 'Kendi rolünüzü değiştiremezsiniz.',
    OpenWorkOrders: 'Teknisyenin açık iş emirleri var. Önce başka teknisyene atayın.',
    default: 'Geçersiz değer.',
  },
};
