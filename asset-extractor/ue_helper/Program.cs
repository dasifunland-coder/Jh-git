// Unreal 리소스 추출 헬퍼.
// GUI(Python)가 실행하며, 진행 상황을 JSON Lines로 stdout에 씁니다.
// 게임 파일은 읽기만 합니다. AES 암호화된 컨테이너는 키 없이 건너뜁니다(우회 기능 없음).
using System.Collections.Concurrent;
using System.Text.Json;
using System.Text.RegularExpressions;
using CUE4Parse.Compression;
using CUE4Parse.FileProvider;
using CUE4Parse.FileProvider.Objects;
using CUE4Parse.MappingsProvider.Usmap;
using CUE4Parse.UE4.Assets.Exports;
using CUE4Parse.UE4.Assets.Exports.Animation;
using CUE4Parse.UE4.Assets.Exports.Material;
using Newtonsoft.Json;
using CUE4Parse.UE4.Assets.Exports.SkeletalMesh;
using CUE4Parse.UE4.Assets.Exports.Sound;
using CUE4Parse.UE4.Assets.Exports.StaticMesh;
using CUE4Parse.UE4.Assets.Exports.Texture;
using CUE4Parse.UE4.Versions;
using CUE4Parse_Conversion;
using CUE4Parse_Conversion.Options;
using CUE4Parse_Conversion.Sounds;
using CUE4Parse_Conversion.Textures;

static class Out
{
    static readonly object Lock = new();
    static readonly System.Text.Json.JsonSerializerOptions Opts = new() { Encoder = System.Text.Encodings.Web.JavaScriptEncoder.UnsafeRelaxedJsonEscaping };
    public static void Emit(object msg) { var s = System.Text.Json.JsonSerializer.Serialize(msg, Opts); lock (Lock) { Console.Out.WriteLine(s); Console.Out.Flush(); } }
    public static void Log(string msg, string level = "info") => Emit(new Dictionary<string, object> { ["type"] = "log", ["level"] = level, ["msg"] = msg });
    public static void Progress(int done, int total, string current) => Emit(new Dictionary<string, object> { ["type"] = "progress", ["done"] = done, ["total"] = total, ["current"] = current });
}

sealed class Options
{
    public string Game = "";
    public string OutDir = "";
    public string Version = "auto";
    public string? Usmap;
    public string? Oodle;
    public HashSet<string> Types = new(StringComparer.OrdinalIgnoreCase) { "texture", "audio", "mesh", "animation", "fx", "spine2d", "loose" };
    public string MeshFormat = "gltf";
    public bool ListOnly;
    public bool Resume = true; // 이미 받은 리소스 건너뛰기
    public bool Dedup = true;  // 내용이 같은 파일은 한 번만 저장
    public int Threads = Math.Max(1, Environment.ProcessorCount - 1);

    public static Options Parse(string[] args)
    {
        var o = new Options();
        for (int i = 0; i < args.Length; i++)
        {
            string Next() => i + 1 < args.Length ? args[++i] : throw new ArgumentException($"{args[i]} 값이 없습니다.");
            switch (args[i])
            {
                case "--game": o.Game = Next(); break;
                case "--out": o.OutDir = Next(); break;
                case "--version": o.Version = Next(); break;
                case "--usmap": o.Usmap = Next(); break;
                case "--oodle": o.Oodle = Next(); break;
                case "--types": o.Types = new(Next().Split(',', StringSplitOptions.RemoveEmptyEntries), StringComparer.OrdinalIgnoreCase); break;
                case "--mesh-format": o.MeshFormat = Next(); break;
                case "--threads": o.Threads = Math.Max(1, int.Parse(Next())); break;
                case "--list": o.ListOnly = true; break;
                case "--no-resume": o.Resume = false; break;
                case "--no-dedup": o.Dedup = false; break;
                default: throw new ArgumentException($"알 수 없는 옵션: {args[i]}");
            }
        }
        if (string.IsNullOrEmpty(o.Game)) throw new ArgumentException("--game 이 필요합니다.");
        if (!o.ListOnly && string.IsNullOrEmpty(o.OutDir)) throw new ArgumentException("--out 이 필요합니다.");
        return o;
    }
}

static class Program
{
    static readonly Dictionary<string, string> CategoryDirs = new()
    {
        ["texture"] = "텍스처", ["audio"] = "오디오", ["mesh"] = "3D모델", ["loose"] = "원본파일",
        ["animation"] = "애니메이션", ["material"] = "머티리얼", ["fx"] = "이펙트",
        ["spine"] = Path.Combine("2D애니메이션", "Spine"), ["live2d"] = Path.Combine("2D애니메이션", "Live2D"),
    };

    // 패키지가 아닌 일반 파일 중 아트/사운드/영상으로 보는 확장자
    static readonly HashSet<string> LooseExts = new(StringComparer.OrdinalIgnoreCase)
    {
        "png", "jpg", "jpeg", "tga", "bmp", "dds", "ttf", "otf", "ufont", "bik", "bk2", "mp4", "webm",
        "wem", "bnk", "ogg", "wav", "mp3", "bank", "usm", "acb", "awb",
    };

    // Spine·Live2D 원본 파일 (패키지가 아닌 일반 파일로 들어 있는 경우)
    static readonly HashSet<string> Spine2DExts = new(StringComparer.OrdinalIgnoreCase) { "skel", "atlas", "moc3" };

    static int Main(string[] args)
    {
        Console.OutputEncoding = System.Text.Encoding.UTF8;
        Options opt;
        try { opt = Options.Parse(args); }
        catch (Exception e) { Out.Log(e.Message, "error"); Done(false, new(), 0, 0); return 2; }

        var counts = new ConcurrentDictionary<string, int>();
        int failed = 0, encrypted = 0;
        try
        {
            using var provider = CreateProvider(opt, ref encrypted);
            if (opt.ListOnly)
            {
                var stats = provider.Files.Values.GroupBy(f => f.Extension.ToLowerInvariant()).OrderByDescending(g => g.Count()).Take(30);
                foreach (var g in stats) Out.Log($"{g.Key}: {g.Count()}");
                Done(true, new(), 0, encrypted);
                return 0;
            }
            M = new Manifest(opt.OutDir);
            if (opt.Resume) { M.Load(); if (M.Count > 0) Out.Log($"이어서 받기: 이전 기록 {M.Count:N0}건을 확인합니다."); }
            Extract(provider, opt, counts, ref failed);
            Done(true, new(counts), failed, encrypted);
            return 0;
        }
        catch (Exception e)
        {
            Out.Log($"추출 중 오류: {e.Message}\n{e}", "error");
            Done(false, new(counts), failed, encrypted);
            return 1;
        }
    }

    static int SkippedExisting, Duplicates;
    static Manifest M = new("");

    static void Done(bool ok, Dictionary<string, int> counts, int failed, int encrypted)
    {
        try { if (!string.IsNullOrEmpty(M.OutDir)) M.Save(); } catch (Exception e) { Out.Log($"추출 기록 저장 실패: {e.Message}", "warn"); }
        Out.Emit(new Dictionary<string, object>
        {
            ["type"] = "done", ["ok"] = ok, ["counts"] = counts, ["failed"] = failed, ["skipped_encrypted"] = encrypted,
            ["skipped_existing"] = SkippedExisting, ["duplicates"] = Duplicates,
        });
    }

    static EGame ResolveGame(string version)
    {
        if (!string.IsNullOrEmpty(version) && version != "auto")
        {
            var name = version.StartsWith("GAME_") ? version : "GAME_UE" + version.Replace('.', '_');
            if (Enum.TryParse<EGame>(name, out var g)) return g;
            var m = Regex.Match(version, @"([45])[._](\d+)");
            if (m.Success)
            {
                // 이 라이브러리가 모르는 새 버전이면 같은 메이저의 최신으로
                return m.Groups[1].Value == "4" ? EGame.GAME_UE4_LATEST : EGame.GAME_UE5_LATEST;
            }
            Out.Log($"엔진 버전 '{version}'을 인식하지 못해 자동으로 둡니다.", "warn");
        }
        return EGame.GAME_UE5_LATEST;
    }

    static DefaultFileProvider CreateProvider(Options opt, ref int encrypted)
    {
        var gamePath = opt.Game;
        string dir = File.Exists(gamePath) ? Path.GetDirectoryName(Path.GetFullPath(gamePath))! : gamePath;
        var game = ResolveGame(opt.Version);
        Out.Log($"엔진 버전: {game}");

        InitOodle(opt, dir);

        var provider = new DefaultFileProvider(dir, SearchOption.AllDirectories, new VersionContainer(game), StringComparer.OrdinalIgnoreCase);
        var usmap = opt.Usmap;
        if (string.IsNullOrEmpty(usmap))
            usmap = Directory.EnumerateFiles(dir, "*.usmap", SearchOption.AllDirectories).FirstOrDefault();
        if (!string.IsNullOrEmpty(usmap) && File.Exists(usmap))
        {
            provider.MappingsContainer = new FileUsmapTypeMappingsProvider(usmap, StringComparer.OrdinalIgnoreCase);
            Out.Log($"매핑 파일 사용: {Path.GetFileName(usmap)}");
        }
        // provider.Initialize()는 폴더의 컨테이너를 하나씩 등록하는데, 그중 하나가 다른 프로그램(게임·런처·업데이터)에
        // 잠겨 있으면 예외로 전체가 멈춥니다. 그래서 직접 등록하면서 잠겼거나 깨진 것만 건너뜁니다.
        int skippedLocked = 0, skippedBad = 0;
        var vfsExts = new[] { ".pak", ".utoc" };
        foreach (var file in Directory.EnumerateFiles(dir, "*.*", SearchOption.AllDirectories)
                     .Where(f => vfsExts.Contains(Path.GetExtension(f).ToLowerInvariant())))
        {
            try { provider.RegisterVfs(file); }
            catch (IOException)
            {
                skippedLocked++;
                Out.Log($"다른 프로그램이 사용 중이라 건너뜀: {Path.GetFileName(file)}", "warn");
            }
            catch (Exception e)
            {
                skippedBad++;
                Out.Log($"컨테이너를 열지 못해 건너뜀 ({Path.GetFileName(file)}): {e.Message}", "warn");
            }
        }
        if (skippedLocked > 0)
            Out.Log($"사용 중인 컨테이너 {skippedLocked}개를 건너뛰었습니다. 게임과 런처(트레이 포함)를 완전히 끈 뒤 다시 시도하면 함께 추출됩니다.", "warn");
        // 암호화되지 않은 컨테이너만 마운트합니다. 마운트 중 일부가 잠겨도 나머지는 살립니다.
        try { provider.Mount(); }
        catch (Exception e) { Out.Log($"일부 컨테이너 마운트 실패(사용 중이거나 손상): {e.Message}", "warn"); }
        foreach (var vfs in provider.UnloadedVfs)
        {
            encrypted++;
            Out.Log($"암호화되어 건너뜀: {vfs.Name}", "warn");
        }
        int encFiles = provider.MountedVfs.Sum(v => v.EncryptedFileCount);
        if (encFiles > 0) Out.Log($"마운트된 컨테이너 안의 암호화된 파일 {encFiles}개는 읽을 수 없습니다.", "warn");
        Out.Log($"컨테이너 {provider.MountedVfs.Count}개 마운트, 파일 {provider.Files.Count}개");
        if (provider.MountedVfs.Count == 0 && encrypted > 0)
            Out.Log("모든 컨테이너가 암호화되어 있습니다. 이 게임은 추출할 수 없습니다.", "error");
        return provider;
    }

    // 압축 해제 라이브러리 준비. 외부에서 내려받지 않고, 게임 폴더·헬퍼 폴더에 있거나 사용자가 지정한 파일만 씁니다.
    static void InitOodle(Options opt, string gameDir)
    {
        try
        {
            string? path = opt.Oodle;
            if (string.IsNullOrEmpty(path))
            {
                var pattern = OperatingSystem.IsWindows() ? "oo2core_*win64.dll" : "liboo2core*.so*";
                path = Directory.EnumerateFiles(gameDir, pattern, SearchOption.AllDirectories).FirstOrDefault()
                       ?? Directory.EnumerateFiles(AppContext.BaseDirectory, pattern).FirstOrDefault();
            }
            if (!string.IsNullOrEmpty(path)) { OodleHelper.Initialize(path); Out.Log($"Oodle 압축 해제기: {Path.GetFileName(path)}"); }
            else Out.Log("참고: Oodle 압축 해제기(oo2core)가 없습니다. Oodle 압축을 쓰는 게임에서 읽기 실패가 많으면 GUI에서 oo2core 파일을 지정하세요.");
        }
        catch (Exception e) { Out.Log($"Oodle 초기화 실패: {e.Message}", "warn"); }

        try
        {
            var name = OperatingSystem.IsWindows() ? "zlib-ng2.dll" : "libz-ng.so";
            var local = Path.Combine(AppContext.BaseDirectory, name);
            if (File.Exists(local)) ZlibHelper.Initialize(local);
        }
        catch (Exception e) { Out.Log($"Zlib 초기화 실패: {e.Message}", "warn"); }
    }

    static ExportOptions MakeExportOptions(Options opt)
    {
        var eo = new ExportOptions(
            meshFormat: opt.MeshFormat.Equals("psk", StringComparison.OrdinalIgnoreCase) ? EMeshFormat.ActorX : EMeshFormat.Gltf2,
            textureFormat: ETextureFormat.Png,
            exportHdrTexturesAsHdr: false,
            exportMaterials: false,
            exportMorphTargets: true);
        return eo;
    }

    static readonly Regex BadChars = new("[<>:\"|?*\\x00-\\x1f]");
    static readonly ConcurrentDictionary<string, byte> Used = new(StringComparer.OrdinalIgnoreCase);

    static string Target(Options opt, string category, string gamePath, string ext, string suffix = "")
    {
        var rel = gamePath.Replace('\\', '/');
        var dir = Path.GetDirectoryName(rel)?.Replace('/', Path.DirectorySeparatorChar) ?? "";
        var stem = BadChars.Replace(Path.GetFileNameWithoutExtension(rel), "_") + suffix;
        dir = BadChars.Replace(dir, "_");
        var baseDir = Path.Combine(opt.OutDir, CategoryDirs[category], dir);
        Directory.CreateDirectory(baseDir);
        var path = Path.Combine(baseDir, stem + "." + ext);
        // 이어서 받기: 기존 파일을 지키려고 새 이름을 씀 / 다시 받기: 같은 이름이면 덮어씀
        for (int i = 1; !Used.TryAdd(path, 0) || (opt.Resume && File.Exists(path)); i++)
            path = Path.Combine(baseDir, $"{stem}_{i}.{ext}");
        return path;
    }

    static void Extract(DefaultFileProvider provider, Options opt, ConcurrentDictionary<string, int> counts, ref int failedRef)
    {
        var exportOptions = MakeExportOptions(opt);
        var files = provider.Files.Values
            .Where(f => (f.IsUePackage && !f.Extension.Equals("umap", StringComparison.OrdinalIgnoreCase))
                        || (opt.Types.Contains("loose") && LooseExts.Contains(f.Extension))
                        || (opt.Types.Contains("spine2d") && Spine2DExts.Contains(f.Extension)))
            .GroupBy(f => f.Path, StringComparer.OrdinalIgnoreCase).Select(g => g.First())
            .OrderBy(f => f.Path, StringComparer.OrdinalIgnoreCase)
            .ToList();
        Out.Log($"검사할 파일 {files.Count}개");
        int done = 0, failed = 0;
        var meshQueue = new ConcurrentQueue<UObject>();
        var animQueue = new ConcurrentQueue<UObject>();

        Parallel.ForEach(files, new ParallelOptions { MaxDegreeOfParallelism = opt.Threads }, file =>
        {
            var n = Interlocked.Increment(ref done);
            if (n % 25 == 0 || n == files.Count) Out.Progress(n, files.Count, file.Path);
            try
            {
                if (!file.IsUePackage)
                {
                    var lkey = "loose:" + file.Path;
                    if (opt.Resume && M.IsDone(lkey)) { Interlocked.Increment(ref SkippedExisting); return; }
                    var data = provider.SaveAsset(file);
                    var lcat = Spine2DExts.Contains(file.Extension)
                        ? (file.Extension.Equals("moc3", StringComparison.OrdinalIgnoreCase) ? "live2d" : "spine") : "loose";
                    Save(opt, lkey, lcat, file.Path, file.Extension.ToLowerInvariant(), "", data, counts);
                    return;
                }
                if (!provider.TryLoadPackage(file, out var pkg) || pkg == null) return;
                foreach (var lazy in pkg.ExportsLazy)
                {
                    UObject obj;
                    try { obj = lazy.Value; }
                    catch { continue; } // 관심 없는 클래스의 파싱 실패는 무시
                    try
                    {
                        var key = file.Path + "#" + obj.Name;
                        bool handled = obj switch
                        {
                            UTexture2D => opt.Types.Contains("texture"),
                            USoundWave => opt.Types.Contains("audio"),
                            _ => false,
                        } || JsonCategory(obj, file, opt) != null;
                        if (handled && opt.Resume && M.IsDone(key)) { Interlocked.Increment(ref SkippedExisting); continue; }
                        if ((obj is UStaticMesh or USkeletalMesh && opt.Types.Contains("mesh") || obj is UAnimSequence && opt.Types.Contains("animation"))
                            && opt.Resume && M.IsDone(SessionKey(obj))) { Interlocked.Increment(ref SkippedExisting); continue; }
                        switch (obj)
                        {
                            case UTexture2D tex when opt.Types.Contains("texture"):
                                SaveTexture(opt, exportOptions, file, tex, key, counts);
                                break;
                            case USoundWave wave when opt.Types.Contains("audio"):
                                SaveSound(opt, file, wave, key, counts);
                                break;
                            case UStaticMesh or USkeletalMesh when opt.Types.Contains("mesh"):
                                meshQueue.Enqueue(obj);
                                break;
                            case UAnimSequence when opt.Types.Contains("animation"):
                                animQueue.Enqueue(obj);
                                break;
                            default:
                                var cat = JsonCategory(obj, file, opt);
                                if (cat != null) SaveJson(opt, file, obj, cat, key, counts);
                                break;
                        }
                    }
                    catch (Exception e)
                    {
                        Interlocked.Increment(ref failed);
                        Out.Log($"{obj.ExportType} 추출 실패 ({file.Path}): {e.Message}", "warn");
                    }
                }
            }
            catch (Exception e)
            {
                Interlocked.Increment(ref failed);
                Out.Log($"패키지 읽기 실패 ({file.Path}): {e.Message}", "warn");
            }
        });

        // 3D 모델과 애니메이션은 CUE4Parse 변환기로 내보냅니다.
        // 애니메이션은 ActorX(.psa) 형식 — Blender의 PSK/PSA 애드온 등에서 불러올 수 있습니다.
        failed += RunSession(meshQueue, Path.Combine(opt.OutDir, CategoryDirs["mesh"]), exportOptions, "3D 모델", "mesh", counts);
        var animOptions = new ExportOptions(meshFormat: EMeshFormat.ActorX, textureFormat: ETextureFormat.Png, exportMaterials: false);
        failed += RunSession(animQueue, Path.Combine(opt.OutDir, CategoryDirs["animation"]), animOptions, "애니메이션", "animation", counts);
        failedRef = failed;
    }

    static int RunSession(ConcurrentQueue<UObject> queue, string dir, ExportOptions options, string label, string key,
                          ConcurrentDictionary<string, int> counts)
    {
        if (queue.IsEmpty) return 0;
        Out.Log($"{label} {queue.Count}개 변환 중...");
        int failed = 0;
        var session = new ExportSession(null);
        foreach (var o in queue) session.Add(o);
        Directory.CreateDirectory(dir);
        var progress = new Progress<ExportProgress>(p =>
        {
            Out.Progress(p.Completed, p.Total, p.LastResult?.ObjectPath ?? "");
            if (p.LastResult is { Success: false } r)
                Out.Log($"{label} 변환 실패 ({r.ObjectPath}): {r.Error?.Message}", "warn");
        });
        try
        {
            var results = session.RunAsync(dir, options, progress, CancellationToken.None).GetAwaiter().GetResult();
            foreach (var r in results.Where(r => r.Success))
            {
                var k = "session:" + r.ObjectPath;
                M.Begin(k);
                foreach (var p in r.DiskFilePaths) M.Record(k, p);
            }
            counts.AddOrUpdate(key, results.Count(r => r.Success), (_, v) => v + results.Count(r => r.Success));
            failed = results.Count(r => !r.Success);
        }
        catch (Exception e)
        {
            Out.Log($"{label} 변환 중 오류: {e.Message}", "warn");
            failed = queue.Count;
        }
        return failed;
    }

    // 설정값을 JSON으로 꺼낼 클래스. 반환값은 저장 분류(없으면 null).
    static string? JsonCategory(UObject obj, GameFile file, Options opt)
    {
        // 언리얼 에셋의 본체 오브젝트는 패키지(파일)와 이름이 같습니다.
        var isMainAsset = obj.Name.Equals(file.NameWithoutExtension, StringComparison.OrdinalIgnoreCase);
        var type = obj.ExportType ?? "";
        if (opt.Types.Contains("fx"))
        {
            if (obj is UMaterialInterface) return "material";
            if (type.StartsWith("Niagara", StringComparison.Ordinal) || type.StartsWith("ParticleSystem", StringComparison.Ordinal)
                || type.StartsWith("ParticleModule", StringComparison.Ordinal) || type is "ParticleEmitter" or "ParticleSpriteEmitter")
            {
                // 이미터·모듈 같은 하위 오브젝트는 상위 시스템 JSON에 포함되므로 최상위만 저장
                return isMainAsset ? "fx" : null;
            }
        }
        if (opt.Types.Contains("animation") && obj is UAnimMontage or UAnimComposite or USkeleton
            || opt.Types.Contains("animation") && (type.StartsWith("BlendSpace", StringComparison.Ordinal) || type == "AimOffsetBlendSpace"))
            return "animation";
        return null;
    }

    static string SessionKey(UObject obj)
    {
        try { return "session:" + obj.GetPathName(); } catch { return "session:" + obj.Name; }
    }

    // 파일 하나를 저장합니다. 같은 내용이 이미 있으면(중복 제거) 기존 파일을 가리키게만 기록합니다.
    static void Save(Options opt, string key, string category, string gamePath, string ext, string suffix, byte[] data,
                     ConcurrentDictionary<string, int> counts)
    {
        var digest = Convert.ToHexString(System.Security.Cryptography.SHA1.HashData(data)).ToLowerInvariant();
        M.Begin(key);
        if (opt.Dedup)
        {
            var dup = M.FindDuplicate(category, digest);
            if (dup != null) { M.Record(key, dup); Interlocked.Increment(ref Duplicates); return; }
        }
        var path = Target(opt, category, gamePath, ext, suffix);
        File.WriteAllBytes(path, data);
        M.Record(key, path);
        M.AddHash(category, digest, path);
        counts.AddOrUpdate(category, 1, (_, v) => v + 1);
    }

    static void SaveJson(Options opt, GameFile file, UObject obj, string category, string key, ConcurrentDictionary<string, int> counts)
    {
        var json = JsonConvert.SerializeObject(new Dictionary<string, object?>
        {
            ["class"] = obj.ExportType,
            ["name"] = obj.Name,
            ["path"] = obj.GetPathName(),
            ["data"] = obj,
        }, Formatting.Indented);
        var suffix = obj.Name.Equals(file.NameWithoutExtension, StringComparison.OrdinalIgnoreCase) ? "" : "_" + obj.Name;
        Save(opt, key, category, file.PathWithoutExtension, "json", suffix, System.Text.Encoding.UTF8.GetBytes(json), counts);
    }

    static void SaveTexture(Options opt, ExportOptions eo, GameFile file, UTexture2D tex, string key, ConcurrentDictionary<string, int> counts)
    {
        var bitmap = TextureDecoder.Decode(tex, eo, CancellationToken.None);
        if (bitmap == null) return;
        var bytes = TextureEncoder.Encode(bitmap, eo, out var ext, CancellationToken.None);
        var suffix = tex.Name.Equals(file.NameWithoutExtension, StringComparison.OrdinalIgnoreCase) ? "" : "_" + tex.Name;
        Save(opt, key, "texture", file.PathWithoutExtension, ext, suffix, bytes, counts);
    }

    static void SaveSound(Options opt, GameFile file, USoundWave wave, string key, ConcurrentDictionary<string, int> counts)
    {
        SoundDecoder.Decode(wave, true, out var format, out var data);
        if (data == null || string.IsNullOrEmpty(format)) return;
        var suffix = wave.Name.Equals(file.NameWithoutExtension, StringComparison.OrdinalIgnoreCase) ? "" : "_" + wave.Name;
        Save(opt, key, "audio", file.PathWithoutExtension, format.ToLowerInvariant(), suffix, data, counts);
    }
}

// 추출 기록. Python 쪽 app/manifest.py 와 같은 형식(.asset_manifest.json)입니다.
sealed class Manifest
{
    public const string FileName = ".asset_manifest.json";
    public readonly string OutDir;
    readonly ConcurrentDictionary<string, List<string>> _items = new();
    readonly ConcurrentDictionary<string, string> _hashes = new();
    int _dirty;

    public Manifest(string outDir) { OutDir = outDir; }
    public int Count => _items.Count;
    string FilePath => Path.Combine(OutDir, FileName);

    public void Load()
    {
        if (!File.Exists(FilePath)) return;
        try
        {
            using var doc = System.Text.Json.JsonDocument.Parse(File.ReadAllText(FilePath));
            if (doc.RootElement.TryGetProperty("items", out var items))
                foreach (var p in items.EnumerateObject())
                    _items[p.Name] = p.Value.EnumerateArray().Select(x => x.GetString() ?? "").ToList();
            if (doc.RootElement.TryGetProperty("hashes", out var hashes))
                foreach (var p in hashes.EnumerateObject())
                    _hashes[p.Name] = p.Value.GetString() ?? "";
        }
        catch { /* 깨진 기록은 무시 */ }
    }

    string Rel(string path) => Path.GetRelativePath(OutDir, path).Replace('\\', '/');
    string Abs(string rel) => Path.Combine(OutDir, rel.Replace('/', Path.DirectorySeparatorChar));

    public bool IsDone(string key) => _items.TryGetValue(key, out var l) && l.All(p => File.Exists(Abs(p)));

    public void Begin(string key) { _items[key] = new List<string>(); Touch(); }

    public void Record(string key, string path)
    {
        var rel = Rel(path);
        var list = _items.GetOrAdd(key, _ => new List<string>());
        lock (list) { if (!list.Contains(rel)) list.Add(rel); }
        Touch();
    }

    public string? FindDuplicate(string category, string digest) =>
        _hashes.TryGetValue(category + ":" + digest, out var rel) && File.Exists(Abs(rel)) ? Abs(rel) : null;

    public void AddHash(string category, string digest, string path) { _hashes[category + ":" + digest] = Rel(path); Touch(); }

    readonly System.Diagnostics.Stopwatch _sinceSave = System.Diagnostics.Stopwatch.StartNew();

    // 건수가 아니라 시간 기준(10초)으로 저장해서, 기록이 커져도 저장 횟수가 늘지 않게 합니다.
    void Touch()
    {
        Interlocked.Increment(ref _dirty);
        if (_sinceSave.Elapsed.TotalSeconds >= 10 && Monitor.TryEnter(_saveLock))
        {
            try { if (_sinceSave.Elapsed.TotalSeconds >= 10) Save(); }
            finally { Monitor.Exit(_saveLock); }
        }
    }

    readonly object _saveLock = new();

    public void Save()
    {
        lock (_saveLock)
        {
            Interlocked.Exchange(ref _dirty, 0);
            _sinceSave.Restart();
            Directory.CreateDirectory(OutDir);
            var data = new Dictionary<string, object>
            {
                ["version"] = 1,
                ["items"] = _items.ToDictionary(kv => kv.Key, kv => { lock (kv.Value) return kv.Value.ToList(); }),
                ["hashes"] = _hashes.ToDictionary(kv => kv.Key, kv => kv.Value),
            };
            var tmp = FilePath + ".tmp";
            File.WriteAllText(tmp, System.Text.Json.JsonSerializer.Serialize(data));
            File.Move(tmp, FilePath, true);
        }
    }
}
