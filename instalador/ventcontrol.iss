; ============================================================================
;  VentControl - instalador para Windows (Inno Setup 6.3 o superior)
;  Se compila con: preparar_instalador.bat   (o abriendo este archivo en Inno Setup)
;  Lea LEEME_INSTALADOR.txt antes de compilar.
; ============================================================================

#define AppNombre "VentControl"
#define AppVersion "1.1"
#define AppJar "ventcontrol_1.1.jar"
; Instalador de PostgreSQL de EnterpriseDB (descargado de enterprisedb.com). Cambie el nombre si baja otra versión.
#define PgInstalador "postgresql-installer.exe"
#define ServicioPg "postgresql-ventcontrol"

#ifexist "recursos\postgresql\postgresql-installer.exe"
  #define ConPostgres
#endif

[Setup]
AppId={{B6F0A1D2-3C47-4E58-9A1B-7D2E5F8C4A10}
AppName={#AppNombre}
AppVersion={#AppVersion}
AppPublisher=Interfase.Global
DefaultDirName={autopf}\{#AppNombre}
DefaultGroupName={#AppNombre}
DisableProgramGroupPage=yes
OutputDir=salida
OutputBaseFilename=Instalador_VentControl_{#AppVersion}
Compression=lzma2
SolidCompression=yes
PrivilegesRequired=admin
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
WizardStyle=modern
ShowLanguageDialog=no
UninstallDisplayIcon={app}\iconabajo.ico
SetupIconFile=..\iconabajo.ico

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "escritorio"; Description: "Crear un acceso directo en el escritorio"; GroupDescription: "Accesos directos:"

[Files]
; programa y librerías (las deja listas preparar_instalador.bat)
Source: "recursos\app\*"; DestDir: "{app}"; Flags: recursesubdirs ignoreversion
; Java propio: el programa no depende de que la PC tenga Java instalado
Source: "recursos\jre\*"; DestDir: "{app}\jre"; Flags: recursesubdirs ignoreversion
; estructura de la base (sacada con pg_dump --schema-only) y scripts sueltos
Source: "recursos\esquema_base.sql"; DestDir: "{app}\sql"; Flags: ignoreversion
Source: "..\sql\*.sql"; DestDir: "{app}\sql"; Flags: ignoreversion skipifsourcedoesntexist
; algunos informes antiguos se leen de src\reports
Source: "..\src\reports\*"; DestDir: "{app}\src\reports"; Flags: recursesubdirs ignoreversion skipifsourcedoesntexist
Source: "..\iconabajo.ico"; DestDir: "{app}"; Flags: ignoreversion
#ifdef ConPostgres
Source: "recursos\postgresql\{#PgInstalador}"; DestDir: "{tmp}"; Flags: dontcopy
#endif

[Icons]
; -Duser.language/country: el programa interpreta los montos con la configuración regional de Paraguay (punto de miles)
Name: "{group}\{#AppNombre}"; Filename: "{app}\jre\bin\javaw.exe"; Parameters: "-Duser.language=es -Duser.country=PY -jar ""{app}\{#AppJar}"""; WorkingDir: "{app}"; IconFilename: "{app}\iconabajo.ico"
Name: "{group}\Configurar conexión a la base de datos"; Filename: "{app}\jre\bin\javaw.exe"; Parameters: "-Duser.language=es -Duser.country=PY -jar ""{app}\{#AppJar}"" --configurar"; WorkingDir: "{app}"; IconFilename: "{app}\iconabajo.ico"
Name: "{group}\Desinstalar {#AppNombre}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#AppNombre}"; Filename: "{app}\jre\bin\javaw.exe"; Parameters: "-Duser.language=es -Duser.country=PY -jar ""{app}\{#AppJar}"""; WorkingDir: "{app}"; IconFilename: "{app}\iconabajo.ico"; Tasks: escritorio

[Run]
Filename: "{app}\jre\bin\javaw.exe"; Parameters: "-Duser.language=es -Duser.country=PY -jar ""{app}\{#AppJar}"""; WorkingDir: "{app}"; Description: "Abrir {#AppNombre} ahora"; Flags: postinstall nowait skipifsilent

[UninstallDelete]
Type: files; Name: "{app}\conexion.default.properties"

[Code]
var
  PaginaModo: TInputOptionWizardPage;
  PaginaPg: TInputQueryWizardPage;
  PaginaRed: TInputQueryWizardPage;
  ChkRed: TNewCheckBox;

{ 0 = instalar PostgreSQL en esta PC, 1 = esta PC es el servidor y PostgreSQL ya esta instalado, 2 = esta PC se conecta a otro servidor }
function Modo: Integer;
begin
  Result := 1;
  if PaginaModo <> nil then
  begin
#ifdef ConPostgres
    Result := PaginaModo.SelectedValueIndex;
#else
    Result := PaginaModo.SelectedValueIndex + 1;
#endif
  end;
end;

function ServidorLocal: Boolean;
begin
  Result := Modo = 0;
end;

procedure InitializeWizard;
begin
  PaginaModo := CreateInputOptionPage(wpSelectDir, 'Base de datos',
    '¿Qué papel tiene esta PC?',
    'VentControl guarda todos los datos en un servidor PostgreSQL. Un solo equipo es el servidor; las demás PC se conectan a él.',
    True, False);
#ifdef ConPostgres
  PaginaModo.Add('Servidor: instalar PostgreSQL en esta PC (la base de datos queda aquí)');
#endif
  PaginaModo.Add('Servidor: esta PC ya tiene PostgreSQL instalado (se conectará como localhost)');
  PaginaModo.Add('Cliente: esta PC se conecta al servidor que está en otra PC de la red');
#ifdef ConPostgres
  PaginaModo.SelectedValueIndex := 2;
#else
  PaginaModo.SelectedValueIndex := 1;
#endif

  PaginaRed := CreateInputQueryPage(PaginaModo.ID, 'Servidor de la red',
    'Datos del servidor al que se conecta esta PC',
    'Escriba la IP (o el nombre) de la PC donde está PostgreSQL. En esa PC puede verla en el asistente de VentControl.');
  PaginaRed.Add('IP o nombre de la PC servidora (por ejemplo 192.168.1.10):', False);
  PaginaRed.Add('Puerto de PostgreSQL:', False);
  PaginaRed.Values[1] := '5432';

#ifdef ConPostgres
  PaginaPg := CreateInputQueryPage(PaginaRed.ID, 'PostgreSQL en esta PC',
    'Datos del servidor que se va a instalar',
    'Anote la contraseña: la va a necesitar para conectar otras PC y para las copias de seguridad.');
  PaginaPg.Add('Puerto:', False);
  PaginaPg.Add('Contraseña del usuario "postgres":', True);
  PaginaPg.Add('Repita la contraseña:', True);
  PaginaPg.Values[0] := '5432';

  ChkRed := TNewCheckBox.Create(PaginaPg);
  ChkRed.Parent := PaginaPg.Surface;
  ChkRed.Caption := 'Permitir que otras PC de la red se conecten a esta (abre el puerto en el Firewall de Windows)';
  ChkRed.Checked := True;
  ChkRed.Left := 0;
  ChkRed.Width := PaginaPg.SurfaceWidth;
  ChkRed.Top := PaginaPg.Edits[2].Top + PaginaPg.Edits[2].Height + ScaleY(16);
#endif
end;

function ShouldSkipPage(PageID: Integer): Boolean;
begin
  Result := False;
  if (PaginaPg <> nil) and (PageID = PaginaPg.ID) then
    Result := not ServidorLocal;
  if (PaginaRed <> nil) and (PageID = PaginaRed.ID) then
    Result := Modo <> 2;
end;

function ClaveValida(const C: String): Boolean;
var
  I: Integer;
begin
  Result := Length(C) >= 6;
  for I := 1 to Length(C) do
    if Pos(C[I], '"''%^&|<>\ ') > 0 then
      Result := False;
end;

function NextButtonClick(CurPageID: Integer): Boolean;
var
  P: Integer;
begin
  Result := True;
  if (PaginaRed <> nil) and (CurPageID = PaginaRed.ID) then
  begin
    P := StrToIntDef(PaginaRed.Values[1], -1);
    if Trim(PaginaRed.Values[0]) = '' then
    begin
      MsgBox('Escriba la IP o el nombre de la PC servidora.', mbError, MB_OK);
      Result := False;
    end
    else if (P < 1) or (P > 65535) then
    begin
      MsgBox('El puerto debe ser un número entre 1 y 65535.', mbError, MB_OK);
      Result := False;
    end;
  end;
  if (PaginaPg <> nil) and (CurPageID = PaginaPg.ID) then
  begin
    P := StrToIntDef(PaginaPg.Values[0], -1);
    if (P < 1) or (P > 65535) then
    begin
      MsgBox('El puerto debe ser un número entre 1 y 65535.', mbError, MB_OK);
      Result := False;
    end
    else if not ClaveValida(PaginaPg.Values[1]) then
    begin
      MsgBox('La contraseña debe tener al menos 6 caracteres y no puede llevar espacios ni estos símbolos: " '' % ^ & | < > \', mbError, MB_OK);
      Result := False;
    end
    else if PaginaPg.Values[1] <> PaginaPg.Values[2] then
    begin
      MsgBox('Las dos contraseñas no coinciden.', mbError, MB_OK);
      Result := False;
    end;
  end;
end;

function Ejecutar(const Archivo, Parametros: String): Integer;
var
  Codigo: Integer;
begin
  if not Exec(Archivo, Parametros, '', SW_HIDE, ewWaitUntilTerminated, Codigo) then
    Codigo := -1;
  Result := Codigo;
end;

procedure CambiarEnArchivo(const Ruta, Buscar, Poner: String);
var
  Lineas: TArrayOfString;
  I: Integer;
begin
  if LoadStringsFromFile(Ruta, Lineas) then
  begin
    for I := 0 to GetArrayLength(Lineas) - 1 do
      StringChangeEx(Lineas[I], Buscar, Poner, True);
    SaveStringsToFile(Ruta, Lineas, False);
  end;
end;

procedure InstalarPostgres;
var
  Puerto, Clave, Prefijo, Datos, Bin, Sql, Servicio: String;
  Codigo, I: Integer;
  Red: Boolean;
begin
  Puerto := PaginaPg.Values[0];
  Clave := PaginaPg.Values[1];
  Red := ChkRed.Checked;
  Servicio := '{#ServicioPg}';
  Prefijo := ExpandConstant('{commonpf64}\PostgreSQL\VentControl');
  Datos := Prefijo + '\data';
  Bin := Prefijo + '\bin';

  WizardForm.StatusLabel.Caption := 'Instalando PostgreSQL (puede tardar varios minutos)...';
  WizardForm.ProgressGauge.Style := npbstMarquee;
  try
    ExtractTemporaryFile('{#PgInstalador}');
    Codigo := Ejecutar(ExpandConstant('{tmp}\{#PgInstalador}'),
      '--mode unattended --unattendedmodeui none --superpassword "' + Clave + '" --serverport ' + Puerto +
      ' --prefix "' + Prefijo + '" --datadir "' + Datos + '" --servicename "' + Servicio + '"' +
      ' --enable-components server,commandlinetools --disable-components pgAdmin,stackbuilder');
    if (Codigo <> 0) or not FileExists(Datos + '\postgresql.conf') then
    begin
      SuppressibleMsgBox('PostgreSQL no se pudo instalar (código ' + IntToStr(Codigo) + ').' + #13#10 +
        'VentControl se instaló igual: puede instalar PostgreSQL a mano y luego usar "Configurar conexión a la base de datos".' + #13#10 +
        'El detalle queda en el archivo install-postgresql.log de la carpeta temporal de Windows.', mbError, MB_OK, IDOK);
      Exit;
    end;

    WizardForm.StatusLabel.Caption := 'Configurando PostgreSQL...';
    { el driver JDBC que usa el programa (9.2) no entiende scram-sha-256: se usa md5 }
    SaveStringToFile(Datos + '\postgresql.conf', #13#10 + '# VentControl' + #13#10 + 'password_encryption = md5' + #13#10, True);
    CambiarEnArchivo(Datos + '\pg_hba.conf', 'scram-sha-256', 'md5');
    if Red then
    begin
      SaveStringToFile(Datos + '\postgresql.conf', 'listen_addresses = ''*''' + #13#10, True);
      SaveStringToFile(Datos + '\pg_hba.conf', #13#10 + '# VentControl: PC de la red local' + #13#10 +
        'host    all             all             0.0.0.0/0               md5' + #13#10, True);
      Ejecutar(ExpandConstant('{sys}\netsh.exe'), 'advfirewall firewall add rule name="VentControl PostgreSQL" dir=in action=allow protocol=TCP localport=' + Puerto);
    end;
    Ejecutar(ExpandConstant('{sys}\net.exe'), 'stop ' + Servicio);
    Ejecutar(ExpandConstant('{sys}\net.exe'), 'start ' + Servicio);
    for I := 1 to 30 do
    begin
      if Ejecutar(Bin + '\pg_isready.exe', '-h 127.0.0.1 -p ' + Puerto) = 0 then
        Break;
      Sleep(1000);
    end;

    { guarda la clave de nuevo, ahora con md5 }
    Sql := ExpandConstant('{tmp}\vc_clave.sql');
    SaveStringToFile(Sql, 'ALTER USER postgres WITH PASSWORD ''' + Clave + ''';' + #13#10, False);
    Ejecutar(ExpandConstant('{cmd}'), '/C set "PGPASSWORD=' + Clave + '" && "' + Bin + '\psql.exe" -h 127.0.0.1 -p ' + Puerto + ' -U postgres -d postgres -f "' + Sql + '"');
    DeleteFile(Sql);

    { sugerencia para el asistente del programa (sin contraseña) }
    SaveStringToFile(ExpandConstant('{app}\conexion.default.properties'),
      'host=localhost' + #13#10 + 'puerto=' + Puerto + #13#10 + 'base=ventcontrol' + #13#10 + 'usuario=postgres' + #13#10, False);
  finally
    WizardForm.ProgressGauge.Style := npbstNormal;
  end;
end;

{ deja sugeridos los datos de conexion para el asistente del programa (sin contrasena) }
procedure GuardarSugerencia(const Servidor, Puerto: String);
begin
  SaveStringToFile(ExpandConstant('{app}\conexion.default.properties'),
    'host=' + Servidor + #13#10 + 'puerto=' + Puerto + #13#10 + 'base=ventcontrol' + #13#10 + 'usuario=postgres' + #13#10, False);
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
  if CurStep = ssPostInstall then
  begin
    if ServidorLocal then
      InstalarPostgres
    else if Modo = 2 then
      GuardarSugerencia(Trim(PaginaRed.Values[0]), Trim(PaginaRed.Values[1]))
    else
      GuardarSugerencia('localhost', '5432');
  end;
end;
