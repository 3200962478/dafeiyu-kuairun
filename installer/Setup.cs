using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Windows.Forms;
using Microsoft.Win32;

static class Installer
{
    public const string APP = "大肥鱼快跑";
    public const string VER = "1.0.8";
    const string UNINSTALL_KEY = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\DafeiYu";

    public static string TargetDir
    {
        get
        {
            string env = Environment.GetEnvironmentVariable("DFY_TARGET");
            if (!string.IsNullOrEmpty(env)) return env;
            return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                                @"Programs\DafeiYu");
        }
    }

    public static void KillRunning()
    {
        foreach (Process p in Process.GetProcessesByName(APP))
        {
            try { p.Kill(); p.WaitForExit(2000); } catch { }
        }
        // 界面跑在 WebView2 子进程里，也要一起关掉，否则会锁住 dll
        try
        {
            using (System.Management.ManagementObjectSearcher searcher =
                new System.Management.ManagementObjectSearcher(
                    "SELECT ProcessId, CommandLine FROM Win32_Process WHERE Name='msedgewebview2.exe'"))
            {
                foreach (System.Management.ManagementObject mo in searcher.Get())
                {
                    string cmd = Convert.ToString(mo["CommandLine"]);
                    if (cmd != null && cmd.IndexOf("DafeiYu", StringComparison.OrdinalIgnoreCase) >= 0)
                    {
                        try { Process.GetProcessById(Convert.ToInt32(mo["ProcessId"])).Kill(); } catch { }
                    }
                }
            }
        }
        catch { }
        System.Threading.Thread.Sleep(800);
    }

    public static void Install(Action<string> status)
    {
        status("正在关闭旧版本…");
        KillRunning();

        status("正在释放文件…");
        Directory.CreateDirectory(TargetDir);

        using (Stream res = Assembly.GetExecutingAssembly().GetManifestResourceStream("payload.zip"))
        using (ZipArchive zip = new ZipArchive(res, ZipArchiveMode.Read))
        {
            foreach (ZipArchiveEntry e in zip.Entries)
            {
                string dest = Path.Combine(TargetDir, e.FullName.Replace('/', Path.DirectorySeparatorChar));
                if (e.FullName.EndsWith("/")) { Directory.CreateDirectory(dest); continue; }
                string dir = Path.GetDirectoryName(dest);
                if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);

                for (int attempt = 0; attempt < 5; attempt++)
                {
                    try
                    {
                        if (File.Exists(dest))
                        {
                            try { File.SetAttributes(dest, FileAttributes.Normal); } catch { }
                            File.Delete(dest);
                        }
                        using (Stream src = e.Open())
                        using (FileStream fs = File.Create(dest))
                        {
                            byte[] buf = new byte[81920];
                            int n;
                            while ((n = src.Read(buf, 0, buf.Length)) > 0) fs.Write(buf, 0, n);
                        }
                        break;
                    }
                    catch (Exception ex)
                    {
                        try
                        {
                            File.AppendAllText(Path.Combine(TargetDir, "install.log"),
                                DateTime.Now.ToString("HH:mm:ss") + "  " + dest + "  -> " + ex.GetType().Name + ": " + ex.Message + "\r\n");
                        }
                        catch { }
                        if (attempt == 4) throw;
                        System.Threading.Thread.Sleep(400);
                    }
                }
            }
        }

        string exe = Path.Combine(TargetDir, APP + ".exe");

        status("正在创建快捷方式…");
        try
        {
            string desktop = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Desktop), APP + ".lnk");
            MakeShortcut(desktop, exe);
        }
        catch { }
        try
        {
            string startMenu = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), APP);
            Directory.CreateDirectory(startMenu);
            MakeShortcut(Path.Combine(startMenu, APP + ".lnk"), exe);
        }
        catch { }

        try
        {
            using (RegistryKey k = Registry.CurrentUser.CreateSubKey(UNINSTALL_KEY))
            {
                k.SetValue("DisplayName", APP);
                k.SetValue("DisplayVersion", VER);
                k.SetValue("Publisher", APP);
                k.SetValue("DisplayIcon", exe);
                k.SetValue("InstallLocation", TargetDir);
                k.SetValue("UninstallString", "\"" + Application.ExecutablePath + "\" --uninstall");
                k.SetValue("NoModify", 1, RegistryValueKind.DWord);
                k.SetValue("NoRepair", 1, RegistryValueKind.DWord);
            }
        }
        catch { }

        status("安装完成");
    }

    public static void Uninstall()
    {
        if (MessageBox.Show("确定卸载「" + APP + "」吗？\n（用户数据和里程会一起删除）", "卸载",
                MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes) return;

        KillRunning();
        try
        {
            string desktop = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Desktop), APP + ".lnk");
            string startMenu = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), APP);
            if (File.Exists(desktop)) File.Delete(desktop);
            if (Directory.Exists(startMenu)) Directory.Delete(startMenu, true);
            Registry.CurrentUser.DeleteSubKeyTree(UNINSTALL_KEY, false);
            if (Directory.Exists(TargetDir)) Directory.Delete(TargetDir, true);
            MessageBox.Show("已卸载。", APP);
        }
        catch (Exception ex)
        {
            MessageBox.Show("卸载时出错：" + ex.Message);
        }
    }

    static void ForceDelete(string dir)
    {
        foreach (string f in Directory.GetFiles(dir, "*", SearchOption.AllDirectories))
        {
            try { File.SetAttributes(f, FileAttributes.Normal); } catch { }
        }
        Directory.Delete(dir, true);
    }

    static void MakeShortcut(string lnkPath, string exePath)
    {
        Type t = Type.GetTypeFromProgID("WScript.Shell");
        object shell = Activator.CreateInstance(t);
        object sc = t.InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { lnkPath });
        Type st = sc.GetType();
        st.InvokeMember("TargetPath", BindingFlags.SetProperty, null, sc, new object[] { exePath });
        st.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, sc, new object[] { Path.GetDirectoryName(exePath) });
        st.InvokeMember("IconLocation", BindingFlags.SetProperty, null, sc, new object[] { exePath + ",0" });
        st.InvokeMember("Description", BindingFlags.SetProperty, null, sc, new object[] { APP });
        st.InvokeMember("Save", BindingFlags.InvokeMethod, null, sc, null);
    }
}

class SetupForm : Form
{
    Button installBtn;
    Label status;

    public SetupForm()
    {
        Text = Installer.APP + " 安装程序  v" + Installer.VER;
        ClientSize = new Size(520, 250);
        FormBorderStyle = FormBorderStyle.FixedDialog;
        StartPosition = FormStartPosition.CenterScreen;
        MaximizeBox = false;
        MinimizeBox = false;
        BackColor = Color.FromArgb(11, 15, 22);
        ForeColor = Color.White;
        Font = new Font("Microsoft YaHei UI", 9f);

        var title = new Label();
        title.Text = Installer.APP;
        title.Font = new Font("Microsoft YaHei UI", 20f, FontStyle.Bold);
        title.ForeColor = Color.FromArgb(77, 107, 254);
        title.SetBounds(24, 18, 460, 40);
        Controls.Add(title);

        var sub = new Label();
        sub.Text = "电脑原生版 · 安装到当前用户，无需管理员权限";
        sub.ForeColor = Color.FromArgb(140, 151, 172);
        sub.SetBounds(26, 62, 460, 22);
        Controls.Add(sub);

        var lb = new Label();
        lb.Text = "安装位置";
        lb.ForeColor = Color.FromArgb(140, 151, 172);
        lb.SetBounds(26, 98, 80, 22);
        Controls.Add(lb);

        var pathBox = new TextBox();
        pathBox.Text = Installer.TargetDir;
        pathBox.ReadOnly = true;
        pathBox.SetBounds(26, 120, 468, 26);
        pathBox.BackColor = Color.FromArgb(28, 34, 48);
        pathBox.ForeColor = Color.White;
        pathBox.BorderStyle = BorderStyle.FixedSingle;
        Controls.Add(pathBox);

        installBtn = new Button();
        installBtn.Text = "开始安装";
        installBtn.SetBounds(300, 168, 194, 42);
        installBtn.FlatStyle = FlatStyle.Flat;
        installBtn.FlatAppearance.BorderSize = 0;
        installBtn.BackColor = Color.FromArgb(53, 208, 127);
        installBtn.ForeColor = Color.FromArgb(6, 20, 12);
        installBtn.Font = new Font("Microsoft YaHei UI", 11f, FontStyle.Bold);
        installBtn.Click += OnInstall;
        Controls.Add(installBtn);

        var cancel = new Button();
        cancel.Text = "取消";
        cancel.SetBounds(200, 168, 90, 42);
        cancel.FlatStyle = FlatStyle.Flat;
        cancel.FlatAppearance.BorderColor = Color.FromArgb(42, 50, 68);
        cancel.BackColor = Color.FromArgb(28, 34, 48);
        cancel.ForeColor = Color.FromArgb(140, 151, 172);
        cancel.Click += (s, e) => Close();
        Controls.Add(cancel);

        status = new Label();
        status.SetBounds(26, 180, 260, 24);
        status.ForeColor = Color.FromArgb(140, 151, 172);
        Controls.Add(status);
    }

    void OnInstall(object sender, EventArgs e)
    {
        installBtn.Enabled = false;
        try
        {
            Installer.Install(m => status.Text = m);
            status.Text = "安装完成，正在启动…";
            Process.Start(Path.Combine(Installer.TargetDir, Installer.APP + ".exe"));
            Close();
        }
        catch (Exception ex)
        {
            installBtn.Enabled = true;
            status.Text = "安装失败";
            MessageBox.Show(ex.Message, "安装失败", MessageBoxButtons.OK, MessageBoxIcon.Error);
        }
    }
}

static class Program
{
    [STAThread]
    static void Main(string[] args)
    {
        Application.EnableVisualStyles();
        Application.SetCompatibleTextRenderingDefault(false);
        if (args.Length > 0 && args[0] == "--uninstall") { Installer.Uninstall(); return; }
        if (args.Length > 0 && args[0] == "--silent")
        {
            try { Installer.Install(m => { }); Console.Write("OK"); }
            catch (Exception ex) { Console.Write("FAIL " + ex.ToString()); }
            return;
        }
        Application.Run(new SetupForm());
    }
}
