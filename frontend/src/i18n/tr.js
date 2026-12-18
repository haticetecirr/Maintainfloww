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

  // Module 2: equipment register (FR-3 to FR-6, FR-28, FR-31)
  equipment: {
    title: 'Ekipmanlar',
    add: 'Yeni ekipman',
    createTitle: 'Yeni ekipman',
    editTitle: 'Ekipmanı düzenle',
    code: 'Kod',
    name: 'Ad',
    category: 'Kategori',
    location: 'Konum',
    brand: 'Marka',
    model: 'Model',
    serialNumber: 'Seri no',
    criticality: 'Kritiklik',
    interval: 'Bakım aralığı (gün)',
    lastMaintenance: 'Son bakım',
    nextMaintenance: 'Sonraki bakım',
    status: 'Durum',
    codeHint: 'Örnek: CNC-01. Harf, rakam ve tire kullanılabilir.',
    nextHint: 'Boş bırakırsanız son bakım + bakım aralığı olarak hesaplanır.',
    statusHint: 'Durum, iş emirlerine göre sistem tarafından otomatik belirlenir.',
    search: 'Kod veya ad ara',
    allCategories: 'Tüm kategoriler',
    allStatuses: 'Tüm durumlar',
    showInactive: 'Pasif ekipmanları göster',
    active: 'Aktif',
    inactive: 'Pasif',
    deactivate: 'Pasife al',
    deactivateConfirm: (code) =>
      `${code} pasife alınsın mı? Yeni arıza bildirimlerinde görünmez, geçmişi silinmez.`,
    created: 'Ekipman oluşturuldu.',
    updated: 'Ekipman güncellendi.',
    deactivated: 'Ekipman pasife alındı.',
    empty: 'Aramanıza uyan ekipman yok.',
    overdue: 'Gecikmiş',
    repeatedFailure: 'Sık arıza',
    repeatedFailureText: (count, days) =>
      `Bu ekipmanda son ${days} günde ${count} arıza kaydı var. Kök neden incelemesi önerilir.`,
    faultCount: (count) => `Son 90 günde ${count} arıza`,
    back: 'Ekipman listesine dön',
    details: 'Ekipman bilgileri',
    openWorkOrders: 'Açık iş emirleri',
    workOrder: 'İş emri',
    noOpenWorkOrders: 'Açık iş emri yok.',
    history: 'Geçmiş (arızalar, bakımlar, bulgular ve parçalar)',
    noHistory: 'Henüz tamamlanmış iş emri yok.',
    plannedMaintenance: 'Planlı bakım',
    reportedBy: 'Bildiren',
    technician: 'Teknisyen',
    createdAt: 'Açılış',
    plannedDate: 'Planlanan tarih',
    completedAt: 'Tamamlanma',
    closedAt: 'Kapanış',
    findings: 'Bulgular',
    actionsTaken: 'Yapılan işlem',
    parts: 'Kullanılan parçalar',
    noParts: 'Parça kullanılmadı',
    impact: 'Üretime etkisi',
  },

  categories: {
    CNC: 'CNC tezgâhı',
    PRESS: 'Pres',
    WELDING_ROBOT: 'Kaynak robotu',
    COMPRESSOR: 'Kompresör',
    CONVEYOR: 'Konveyör',
    AUXILIARY: 'Yardımcı ünite',
  },

  criticality: {
    CRITICAL: 'Kritik',
    NORMAL: 'Normal',
  },

  equipmentStatus: {
    RUNNING: 'Çalışıyor',
    UNDER_MAINTENANCE: 'Bakımda',
    OUT_OF_ORDER: 'Arızalı',
  },

  workOrderTypes: {
    FAULT: 'Arıza',
    PLANNED: 'Planlı bakım',
  },

  workOrderStatus: {
    OPEN: 'Açık',
    ASSIGNED: 'Atandı',
    IN_PROGRESS: 'Devam ediyor',
    ON_HOLD: 'Beklemede',
    COMPLETED: 'Tamamlandı',
    CLOSED: 'Kapatıldı',
    REJECTED: 'Reddedildi',
  },

  priorities: {
    URGENT: 'Acil',
    HIGH: 'Yüksek',
    MEDIUM: 'Orta',
    LOW: 'Düşük',
  },

  impacts: {
    NO_IMPACT: 'Etkisi yok',
    SLOWED: 'Yavaşladı',
    STOPPED: 'Üretim durdu',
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
    EquipmentOpenWorkOrders: 'Ekipmanın açık iş emirleri var. Önce kapatılmaları veya reddedilmeleri gerekir.',
    Positive: 'Sıfırdan büyük olmalıdır.',
    Max: 'Değer çok büyük.',
    BeforeLast: 'Sonraki bakım, son bakımdan sonra olmalıdır.',
    FutureDate: 'Son bakım tarihi ileri bir tarih olamaz.',
    default: 'Geçersiz değer.',
  },
};
