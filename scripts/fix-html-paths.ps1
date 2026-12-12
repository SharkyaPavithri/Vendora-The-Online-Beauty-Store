$root = Join-Path $PSScriptRoot "..\src\main\resources"
$htmlFiles = Get-ChildItem -Path $root -Recurse -Filter *.html

foreach ($file in $htmlFiles) {
    $c = [IO.File]::ReadAllText($file.FullName)
    $orig = $c

    $c = $c -replace '(?m)^\s*<link href="https://fonts\.googleapis\.com/css2\?family=Roboto[^"]+">\s*\r?\n', ''

    $c = $c -replace 'href="\.\./css/vendora\.css"', 'href="/css/vendora.css"'
    $c = $c -replace 'href="\.\./\.\./static/css/vendora\.css"', 'href="/css/vendora.css"'

    $c = $c -replace 'src="\.\./\.\./static/js/', 'src="/js/'
    $c = $c -replace 'src="\.\./js/', 'src="/js/'

    $c = $c -replace 'src="\.\./\.\./static/images/', 'src="/images/'
    $c = $c -replace 'src="\.\./images/', 'src="/images/'
    $c = $c -replace 'url\(''\.\./\.\./static/images/', "url('/images/"
    $c = $c -replace 'url\("\.\./\.\./static/images/', 'url("/images/'
    $c = $c -replace 'url\(''\.\./images/', "url('/images/"
    $c = $c -replace 'url\("\.\./images/', 'url("/images/'

    $c = $c -replace 'href="\.\./\.\./static/html/', 'href="/html/'
    $c = $c -replace 'href="\.\./\.\./templates/', 'href="/templates/'
    $c = $c -replace 'href="\.\./templates/', 'href="/templates/'
    $c = $c -replace 'href="\.\./admin/', 'href="/templates/admin/'
    $c = $c -replace 'href="\.\./supplier/', 'href="/templates/supplier/'
    $c = $c -replace 'href="\.\./agent/', 'href="/templates/agent/'
    $c = $c -replace 'href="\.\./auth/', 'href="/templates/auth/'
    $c = $c -replace 'href="\.\./partnership/', 'href="/templates/partnership/'
    $c = $c -replace 'href="\.\./html/', 'href="/html/'
    $c = $c -replace 'href="\.\./\.\./templates/guest/shopping\.html"', 'href="/shop"'
    $c = $c -replace 'href="../../templates/guest/shopping\.html"', 'href="/shop"'

    $c = $c -replace 'class="btn-primary"', 'class="btn btn-primary"'
    $c = $c -replace 'class="btn-secondary"', 'class="btn btn-secondary"'
    $c = $c -replace 'class="btn-cancel"', 'class="btn btn-cancel"'

    if ($file.FullName -match '\\templates\\guest\\') {
        $c = $c -replace 'href="(shopping|cart|checkout|orders|tracking|notification|product|receipt)\.html"', 'href="/templates/guest/$1.html"'
    }

    if ($file.FullName -notmatch '\\templates\\(admin|agent|supplier)\\') {
        $c = [regex]::Replace($c, '<footer[^>]*>[\s\S]*?</footer>', '<footer id="siteFooter" class="site-footer footer" role="contentinfo"></footer>', 1)
    }

    if ($c -ne $orig) {
        [IO.File]::WriteAllText($file.FullName, $c)
        Write-Output $file.FullName
    }
}
