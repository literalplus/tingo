package li.l1t.tingo;

import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Controls displaying of error messages.
 *
 * @author <a href="http://xxyy.github.io/">xxyy</a>
 * @since 7.4.16
 */
@Controller
public class TingoErrorController implements ErrorController {
    @RequestMapping(value = "/error")
    public String errorHtml(HttpServletRequest request, Model model) {
        Object errCodeObj = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int errorCode = errCodeObj == null ? 0 : (int) errCodeObj;
        model.addAttribute("errorCode", errCodeObj);
        model.addAttribute("errorType", request.getAttribute(RequestDispatcher.ERROR_EXCEPTION));

        return switch (errorCode) {
            case 401 -> "error/401";
            default -> "error/generic";
        };
    }
}
