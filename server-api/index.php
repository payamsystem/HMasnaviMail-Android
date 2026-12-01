<?php
declare(strict_types=1);
require dirname(__DIR__) . '/inc/bootstrap.php';
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');

function out(int $status, array $data): never { http_response_code($status); echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES); exit; }
function body_json(): array { $v = json_decode(file_get_contents('php://input'), true); return is_array($v) ? $v : []; }
function bearer(): string {
    $h = $_SERVER['HTTP_AUTHORIZATION'] ?? '';
    if (!$h && function_exists('getallheaders')) { $hs = getallheaders(); $h = $hs['Authorization'] ?? $hs['authorization'] ?? ''; }
    return preg_match('/^Bearer\s+([A-Fa-f0-9]{64})$/', $h, $m) ? $m[1] : '';
}
function api_user(): int {
    $raw = bearer(); if ($raw === '') out(401, ['ok'=>false,'error'=>'unauthorized']);
    $st = db()->prepare('SELECT user_id FROM app_tokens WHERE token_hash=? AND expires_at > NOW() LIMIT 1');
    $st->execute([hash('sha256', $raw)]); $uid = $st->fetchColumn();
    if (!$uid) out(401, ['ok'=>false,'error'=>'unauthorized']);
    return (int)$uid;
}

try {
    db()->exec("CREATE TABLE IF NOT EXISTS app_tokens (
      id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
      user_id INT NOT NULL,
      token_hash CHAR(64) NOT NULL UNIQUE,
      created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
      expires_at DATETIME NOT NULL,
      INDEX(user_id), INDEX(expires_at)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

    $path = parse_url($_SERVER['REQUEST_URI'] ?? '/', PHP_URL_PATH) ?: '/';
    $path = preg_replace('~^.*?/api/v1~', '', $path);
    $method = $_SERVER['REQUEST_METHOD'] ?? 'GET';

    if ($path === '/login' && $method === 'POST') {
        $b = body_json(); $username = trim((string)($b['username'] ?? '')); $password = (string)($b['password'] ?? '');
        if ($username === '' || $password === '' || strlen($username) > 40 || strlen($password) > 1024) out(422, ['ok'=>false,'error'=>'نام کاربری و رمز عبور الزامی است.']);
        $st = db()->prepare('SELECT id,password_hash FROM users WHERE username=? LIMIT 1'); $st->execute([$username]); $u = $st->fetch();
        if (!$u || !password_verify($password, $u['password_hash'])) out(401, ['ok'=>false,'error'=>'نام کاربری یا رمز عبور اشتباه است.']);
        $token = bin2hex(random_bytes(32));
        $st = db()->prepare('INSERT INTO app_tokens(user_id,token_hash,expires_at) VALUES(?,?,DATE_ADD(NOW(), INTERVAL 30 DAY))');
        $st->execute([(int)$u['id'], hash('sha256',$token)]);
        out(200, ['ok'=>true,'token'=>$token,'expires_in'=>2592000,'user'=>['id'=>(int)$u['id'],'username'=>$username]]);
    }

    if ($path === '/logout' && $method === 'POST') {
        $raw = bearer(); if ($raw !== '') db()->prepare('DELETE FROM app_tokens WHERE token_hash=?')->execute([hash('sha256',$raw)]);
        out(200, ['ok'=>true]);
    }

    $uid = api_user();
    if ($path === '/me' && $method === 'GET') {
        $st = db()->prepare('SELECT id,username,created_at FROM users WHERE id=?'); $st->execute([$uid]);
        out(200, ['ok'=>true,'user'=>$st->fetch()]);
    }
    if ($path === '/overview' && $method === 'GET') {
        $counts = [];
        $tables = ['contacts'=>'contacts','events'=>'events','tasks'=>'tasks','notes'=>'notes','projects'=>'projects','goals'=>'goals','habits'=>'habits','files'=>'files','trips'=>'trips','library'=>'library'];
        foreach ($tables as $key=>$table) {
            // Table names are fixed constants above, never user input.
            $counts[$key] = (int)db()->query("SELECT COUNT(*) FROM `$table`")->fetchColumn();
        }
        out(200, ['ok'=>true,'counts'=>$counts]);
    }
    out(404, ['ok'=>false,'error'=>'not_found']);
} catch (Throwable $e) {
    error_log('mobile api: '.$e->getMessage());
    out(500, ['ok'=>false,'error'=>'server_error']);
}
