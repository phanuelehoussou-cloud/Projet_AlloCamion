@echo off
setlocal
cd /d "%~dp0"

set "M2=%USERPROFILE%\.m2\repository"
set "CP=target\classes"
set "CP=%CP%;%M2%\org\postgresql\postgresql\42.7.4\postgresql-42.7.4.jar"
set "CP=%CP%;%M2%\org\openjfx\javafx-base\17.0.12\javafx-base-17.0.12-win.jar"
set "CP=%CP%;%M2%\org\openjfx\javafx-graphics\17.0.12\javafx-graphics-17.0.12-win.jar"
set "CP=%CP%;%M2%\org\openjfx\javafx-controls\17.0.12\javafx-controls-17.0.12-win.jar"
set "CP=%CP%;%M2%\org\openjfx\javafx-fxml\17.0.12\javafx-fxml-17.0.12-win.jar"

if not exist "target\classes\com\allocamion\app\Launcher.class" (
    echo [ALLOCAMION] Classes non compilees. Compilez d'abord le projet avec Maven ou IntelliJ IDEA.
    pause
    exit /b 1
)

start "" javaw -Dfile.encoding=UTF-8 -cp "%CP%" com.allocamion.app.Launcher
endlocal
